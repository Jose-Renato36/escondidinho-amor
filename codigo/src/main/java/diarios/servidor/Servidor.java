package diarios.servidor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import diarios.Aplicacao;
import diarios.empresas.ClienteBrasilApi;
import diarios.persistencia.Banco;
import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** O painel no navegador: recebe os pedidos e escolhe a pagina. So atende este computador. */
public class Servidor {

    private static final int PORTA_PADRAO = 8080;
    private static final int TENTATIVAS_DE_PORTA = 10;
    private static final int DIAS_NA_PARTIDA = 1;
    private static final String HTML = "text/html; charset=utf-8";

    private final Contexto contexto;
    private final List<Pagina> paginas = new ArrayList<>();
    private final PaginaContratos contratos;
    private final PaginaEmpresas empresas;
    private final PaginaAjuda ajuda;
    private final Moldura moldura;
    private HttpServer http;
    private int porta;

    public Servidor(Aplicacao aplicacao) {
        this(new Contexto(aplicacao));
    }

    /** Usado pela janela JavaFX: os dois dividem a mesma conexao com o banco. */
    public Servidor(Aplicacao aplicacao, Banco banco) {
        this(new Contexto(aplicacao, banco, new ClienteBrasilApi()));
    }

    Servidor(Contexto contexto) {
        this.contexto = contexto;
        contratos = new PaginaContratos(contexto);
        empresas = new PaginaEmpresas(contexto);
        ajuda = new PaginaAjuda(contexto);
        paginas.add(new PaginaInicio(contexto));
        paginas.add(contratos);
        paginas.add(empresas);
        paginas.add(new PaginaAtos(contexto));
        paginas.add(new PaginaNormas());
        paginas.add(new PaginaGraficos(contexto));
        paginas.add(new PaginaBuscar(contexto));
        paginas.add(ajuda);
        moldura = new Moldura(contexto, paginas);
    }

    public static void main(String[] args) {
        boolean coletarNaPartida = true;
        boolean abrirNavegador = true;
        int porta = PORTA_PADRAO;
        for (String a : args) {
            if (a.equals("--sem-coleta")) {
                coletarNaPartida = false;
            } else if (a.equals("--sem-navegador")) {
                abrirNavegador = false;
            } else if (a.startsWith("--porta=")) {
                porta = Integer.parseInt(a.substring("--porta=".length()));
            }
        }

        System.out.println("Diarios Oficiais - painel no navegador");
        System.out.println("pasta de trabalho: " + System.getProperty("user.dir"));

        Aplicacao aplicacao = new Aplicacao();
        System.out.println("lendo os diarios que ja estao na pasta...");
        aplicacao.processarPasta();

        Servidor servidor = new Servidor(aplicacao);
        if (!servidor.iniciar(porta)) {
            return;
        }

        String url = "http://localhost:" + servidor.porta;
        System.out.println();
        System.out.println("PAINEL NO AR: " + url);
        System.out.println("(para parar: feche esta janela, botao vermelho do IntelliJ ou Ctrl+C)");
        System.out.println();

        if (abrirNavegador) {
            abrirNoNavegador(url);
        }
        if (coletarNaPartida) {
            System.out.println("coletando " + DIAS_NA_PARTIDA + " dia(s) para tras "
                    + "das fontes ligadas, em segundo plano...");
            aplicacao.coletarEmSegundoPlano(DIAS_NA_PARTIDA);
        }
    }

    public boolean iniciar(int portaDesejada) {
        for (int p = portaDesejada; p < portaDesejada + TENTATIVAS_DE_PORTA; p++) {
            try {
                http = HttpServer.create(new InetSocketAddress("localhost", p), 0);
                porta = http.getAddress().getPort();
                break;
            } catch (BindException e) {
                System.out.println("porta " + p + " ocupada, tentando a proxima...");
            } catch (IOException e) {
                System.out.println("nao consegui abrir o servidor: " + e.getMessage());
                return false;
            }
        }
        if (http == null) {
            System.out.println("nenhuma porta livre entre " + portaDesejada + " e "
                    + (portaDesejada + TENTATIVAS_DE_PORTA - 1));
            return false;
        }
        http.createContext("/", this::atender);
        http.setExecutor(null);
        http.start();
        return true;
    }

    public void parar() {
        if (http != null) {
            http.stop(0);
        }
    }

    public int getPorta() {
        return porta;
    }

    private void atender(HttpExchange troca) throws IOException {
        try {
            if (!enderecoLocal(troca.getRequestHeaders().getFirst("Host"))) {
                responder(troca, 403, HTML, "endereço não permitido");
            } else if (troca.getRequestMethod().equalsIgnoreCase("POST")) {
                agir(troca);
            } else {
                mostrar(troca);
            }
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            responder(troca, 500, HTML, "<!DOCTYPE html><meta charset=\"utf-8\"><p>Algo deu errado: "
                    + Html.esc(String.valueOf(e.getMessage())) + "</p><p><a href=\"/\">Voltar ao início</a></p>");
        }
    }

    private void mostrar(HttpExchange troca) throws IOException, SQLException {
        String caminho = troca.getRequestURI().getPath();
        if (caminho.equals("/estilo.css")) {
            arquivo(troca, "estilo.css", "text/css; charset=utf-8");
            return;
        }
        if (caminho.equals("/app.js")) {
            arquivo(troca, "app.js", "text/javascript; charset=utf-8");
            return;
        }
        contexto.sincronizar();
        String consulta = troca.getRequestURI().getRawQuery();
        Pedido pedido = new Pedido(consulta, contexto.app);
        if (caminho.equals("/contratos.csv")) {
            troca.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"contratos.csv\"");
            responder(troca, 200, "text/csv; charset=utf-8", contratos.csv(pedido));
            return;
        }
        if (caminho.equals("/diario")) {
            responder(troca, 200, HTML, moldura.montar(null, pedido, "Texto do diário",
                    "O texto como o programa o lê e como veio do arquivo.",
                    ajuda.diario(Formulario.parametro(consulta, "arquivo"))));
            return;
        }
        for (Pagina p : paginas) {
            if (p.caminho().equals(caminho)) {
                responder(troca, 200, HTML, moldura.montar(p, pedido, p.titulo(), p.descricao(), p.montar(pedido)));
                return;
            }
        }
        responder(troca, 404, HTML, moldura.montar(null, pedido, "Página não encontrada", caminho,
                Html.vazio("Esse endereço não existe", "Volte ao início pelo menu.", Html.botao("Início", "/", true))));
    }

    /** Tudo que muda alguma coisa chega por POST e termina voltando para uma pagina. */
    private void agir(HttpExchange troca) throws IOException, SQLException {
        if (!pedidoDoProprioPainel(troca)) {
            responder(troca, 403, HTML, "pedido vindo de outro site: recusado");
            return;
        }
        String caminho = troca.getRequestURI().getPath();
        String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String volta = destinoSeguro(Formulario.parametro(corpo, "volta"));
        Aplicacao app = contexto.app;
        switch (caminho) {
            case "/coletar" -> {
                boolean comecou = app.coletarEmSegundoPlano(Formulario.inteiro(corpo, "dias", 1),
                        Formulario.parametro(corpo, "refazer").equals("sim"));
                volta = comecou ? volta : comAviso(volta, "aviso", "ocupado");
            }
            case "/descobrir" -> app.descobrirEmSegundoPlano();
            case "/processar" -> {
                if (!app.isOcupado()) {
                    app.processarPasta();
                }
            }
            case "/fonte" -> app.alternarFonte(Formulario.parametro(corpo, "codigo"));
            case "/fontes" -> app.ligarTodas(Formulario.parametro(corpo, "ligar").equals("sim"));
            case "/empresa/consultar" -> {
                String erro = contexto.consultar(Formulario.parametro(corpo, "cnpj"));
                volta = erro.isEmpty() ? volta : comAviso(volta, "erro", erro);
            }
            case "/empresas/consultar-todas" -> {
                contexto.sincronizar();
                int interrogacao = volta.indexOf('?');
                Pedido p = new Pedido(interrogacao < 0 ? "" : volta.substring(interrogacao + 1), app);
                contexto.consultarVarias(empresas.semFicha(p));
            }
            default -> {
                responder(troca, 404, HTML, "ação desconhecida");
                return;
            }
        }
        troca.getResponseHeaders().set("Location", volta);
        troca.sendResponseHeaders(303, -1);
        troca.close();
    }

    /** Recusa nomes estranhos no cabecalho Host (outro site apontando um dominio para 127.0.0.1). */
    static boolean enderecoLocal(String host) {
        if (host == null) {
            return false;
        }
        String nome = host.replaceFirst(":\\d+$", "");
        return nome.equals("localhost") || nome.equals("127.0.0.1") || nome.equals("[::1]");
    }

    /** Um site qualquer nao pode mandar o programa coletar: a origem tem de ser o proprio painel. */
    private static boolean pedidoDoProprioPainel(HttpExchange troca) {
        String origem = troca.getRequestHeaders().getFirst("Origin");
        return origem == null || origem.equals("http://" + troca.getRequestHeaders().getFirst("Host"));
    }

    /** So volta para um caminho do proprio painel. */
    static String destinoSeguro(String volta) {
        return volta.startsWith("/") && !volta.startsWith("//") && volta.indexOf('\r') < 0
                && volta.indexOf('\n') < 0 ? volta : "/";
    }

    private static String comAviso(String destino, String chave, String valor) {
        return destino + (destino.contains("?") ? "&" : "?") + chave + "=" + Formulario.codificar(valor);
    }

    private void arquivo(HttpExchange troca, String nome, String tipo) throws IOException {
        try (InputStream entrada = Servidor.class.getResourceAsStream("/diarios/web/" + nome)) {
            if (entrada == null) {
                responder(troca, 404, tipo, "");
                return;
            }
            responder(troca, 200, tipo, new String(entrada.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private void responder(HttpExchange troca, int status, String tipo, String corpo) throws IOException {
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", tipo);
        troca.getResponseHeaders().set("Cache-Control", "no-store");
        troca.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        troca.sendResponseHeaders(status, bytes.length);
        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(bytes);
        }
    }

    private static void abrirNoNavegador(String url) {
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Exception e) {
            System.out.println("nao consegui abrir o navegador sozinho: " + e.getMessage());
        }
        System.out.println("abra no navegador: " + url);
    }
}
