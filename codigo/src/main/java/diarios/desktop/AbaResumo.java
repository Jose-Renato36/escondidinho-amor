package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Cobertura;
import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import java.util.ArrayList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** A primeira tela: o essencial do periodo, e cada numero leva ao que ele conta. */
public class AbaResumo implements Aba {

    private static final String TITULO = "Início";
    private static final int MAIORES = 5;

    private final Aplicacao app;
    private final Acervo acervo;
    private final Navegador navegador;
    private final VBox caixa = new VBox(16);
    private final Node conteudo;

    AbaResumo(Aplicacao app, Acervo acervo, Navegador navegador) {
        this.app = app;
        this.acervo = acervo;
        this.navegador = navegador;
        caixa.setPadding(new Insets(20, 24, 24, 24));
        caixa.setMaxWidth(1100);
        ScrollPane rolagem = new ScrollPane(caixa);
        rolagem.setFitToWidth(true);
        conteudo = rolagem;
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "O que as prefeituras publicaram, em poucos números. Clique em um deles para ver os detalhes.";
    }

    @Override
    public Node getConteudo() {
        return conteudo;
    }

    @Override
    public void atualizar() {
        caixa.getChildren().clear();
        Cobertura c = acervo.visao().getCobertura();
        if (c.getTotalAtos() == 0) {
            caixa.getChildren().add(semNada(c));
            return;
        }
        int contratos = acervo.visao().getPainel().getContratos().size();
        int empresas = acervo.visao().getPainel().ranking().size();

        HBox numeros = new HBox(12,
                Estilo.destaque(Rotulos.reaisCurto(acervo.visao().getPainel().total()),
                        "em " + Rotulos.plural(contratos, "contratação", "contratações"),
                        "Ver contratos", () -> navegador.abrirContratos(null)),
                Estilo.destaque(String.valueOf(empresas), "empresas contratadas",
                        "Ver empresas", () -> navegador.abrirEmpresas(null)),
                Estilo.destaque(String.valueOf(c.getTotalAtos()), "atos publicados",
                        "Ver atos", () -> navegador.abrirAtos(null)),
                Estilo.destaque(c.getUtilizaveis() + " de " + c.getLidos(), "diários lidos",
                        "Buscar mais", () -> navegador.abrirColeta(acervo.uf())));

        Label periodo = new Label(periodo());
        periodo.getStyleClass().add("title-3");
        periodo.setWrapText(true);

        caixa.getChildren().addAll(periodo, numeros, avisoDeLeitura(c));
        if (acervo.uf() == null && contratos > 0) {
            caixa.getChildren().add(porEstado());
        }
        if (contratos > 0) {
            caixa.getChildren().add(maioresEmpresas());
        }
        caixa.getChildren().add(Estilo.titulo("O que chama atenção"));
        for (Achado a : acervo.visao().getInterpretacao().getAchados()) {
            caixa.getChildren().add(cartaoDoAchado(a));
        }
    }

    /** "Belo Horizonte e Recife · 11/03/2026 a 29/09/2026" */
    private String periodo() {
        ArrayList<String> municipios = new ArrayList<>();
        String menor = "";
        String maior = "";
        for (Diario d : acervo.visao().getDiarios()) {
            if (!d.isUtilizavel()) {
                continue;
            }
            String nome = Rotulos.municipio(d.getMunicipio());
            if (!municipios.contains(nome)) {
                municipios.add(nome);
            }
            if (menor.isEmpty() || d.getData().compareTo(menor) < 0) {
                menor = d.getData();
            }
            if (d.getData().compareTo(maior) > 0) {
                maior = d.getData();
            }
        }
        String onde = municipios.size() > 4 ? municipios.size() + " municípios"
                : String.join(", ", municipios);
        String quando = menor.equals(maior) ? Rotulos.data(menor) : Rotulos.data(menor) + " a " + Rotulos.data(maior);
        return onde + "  ·  " + quando;
    }

    /** Filtro sem resultado: diz por que e oferece as duas saidas. */
    private Node semNada(Cobertura c) {
        if (!acervo.temFiltro()) {
            return Estilo.vazio("Ainda não há diários para mostrar",
                    "Busque os diários mais recentes ou coloque arquivos na pasta dados/diarios.",
                    Estilo.botaoPrincipal("Buscar diários", () -> navegador.abrirColeta(null)));
        }
        String onde = acervo.uf() == null ? "esse filtro" : Rotulos.estado(acervo.uf());
        VBox caixaVazia = Estilo.vazio(c.getRecusados() > 0
                        ? "Há diário, mas não deu para ler" : "Nenhum diário guardado para " + onde,
                c.getRecusados() > 0 ? "É um PDF escaneado, sem texto." : "Busque publicações desse estado ou "
                        + "volte a ver todos.",
                Estilo.botaoPrincipal("Buscar diários", () -> navegador.abrirColeta(acervo.uf())));
        caixaVazia.getChildren().add(Estilo.botao("Limpar filtros", navegador::limparFiltros));
        return caixaVazia;
    }

    /** Uma barra por estado com diarios; clicar filtra o programa inteiro por ele. */
    private Node porEstado() {
        java.util.TreeMap<String, Double> total = new java.util.TreeMap<>();
        java.util.TreeMap<String, java.util.TreeSet<String>> municipios = new java.util.TreeMap<>();
        for (Diario d : acervo.visao().getDiarios()) {
            if (!d.isUtilizavel()) {
                continue; // "R$ 0,00" para um diario que nem foi lido enganaria
            }
            String uf = Rotulos.uf(d.getMunicipio());
            total.putIfAbsent(uf, 0.0);
            municipios.computeIfAbsent(uf, k -> new java.util.TreeSet<>()).add(Rotulos.municipio(d.getMunicipio()));
        }
        for (Contrato k : acervo.visao().getPainel().getContratos()) {
            total.merge(Rotulos.uf(k.getMunicipio()), k.getValor(), Double::sum);
        }
        double maior = java.util.Collections.max(total.values());
        ArrayList<String> ordem = new ArrayList<>(total.keySet());
        ordem.sort((a, b) -> Double.compare(total.get(b), total.get(a)));
        VBox cartao = Estilo.cartao(Estilo.titulo("Por estado"), Estilo.discreto(
                "Soma só os municípios com diários guardados, não o estado inteiro. Clique para filtrar."));
        cartao.setSpacing(2);
        for (String uf : ordem) {
            String nomes = String.join(", ", municipios.get(uf));
            cartao.getChildren().add(Estilo.barra(Rotulos.estado(uf) + " (" + uf + ")",
                    Contrato.formatarReal(total.get(uf)), maior == 0 ? 0 : total.get(uf) / maior,
                    "Municípios: " + nomes, () -> navegador.filtrarEstado(uf)));
        }
        return cartao;
    }

    /** Honestidade sempre visivel: leitura automatica erra, e nem todo diario pode ser lido. */
    private Node avisoDeLeitura(Cobertura c) {
        String frase = "Os dados são lidos automaticamente e podem ter erros. Antes de citar um número, "
                + "confira o trecho do diário na tela de Contratos.";
        if (c.getRecusados() > 0) {
            frase += " " + Rotulos.plural(c.getRecusados(), "diário não pôde ser lido",
                    "diários não puderam ser lidos") + " (PDF escaneado).";
        }
        VBox faixa = Estilo.cartao(Estilo.texto(frase));
        faixa.getStyleClass().add("faixa-aviso");
        return faixa;
    }

    private Node maioresEmpresas() {
        VBox cartao = Estilo.cartao(Estilo.titulo("Empresas com maior valor contratado"));
        cartao.setSpacing(2);
        ArrayList<Fornecedor> ranking = acervo.visao().getPainel().ranking();
        double maior = ranking.get(0).getTotal();
        for (int i = 0; i < Math.min(MAIORES, ranking.size()); i++) {
            Fornecedor f = ranking.get(i);
            cartao.getChildren().add(Estilo.barra(acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()),
                    f.getTotalFormatado(), f.getTotal() / maior,
                    "CNPJ " + f.getCnpj() + " · clique para ver a empresa",
                    () -> navegador.abrirEmpresas(f.getCnpj())));
        }
        double total = acervo.visao().getPainel().total();
        Contrato primeiro = acervo.visao().getPainel().getContratos().get(0);
        for (Contrato k : acervo.visao().getPainel().getContratos()) {
            if (k.getValor() > primeiro.getValor()) {
                primeiro = k;
            }
        }
        Contrato destaque = primeiro;
        HBox rodape = new HBox(12, Estilo.discreto("Total do período: " + Contrato.formatarReal(total)),
                Estilo.botao("Ver o maior contrato", () -> navegador.abrirContratos(destaque)));
        rodape.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(rodape.getChildren().get(0), Priority.ALWAYS);
        ((Label) rodape.getChildren().get(0)).setMaxWidth(Double.MAX_VALUE);
        rodape.setPadding(new Insets(8, 0, 0, 0));
        cartao.getChildren().add(rodape);
        return cartao;
    }

    /** O tipo vai escrito na etiqueta: a cor ajuda, mas nao e o unico sinal. */
    private static Node cartaoDoAchado(Achado a) {
        Label etiqueta;
        String borda;
        if (Achado.ATENCAO.equals(a.getNivel())) {
            etiqueta = Estilo.chip("Vale olhar", "aviso");
            borda = "borda-aviso";
        } else if (Achado.LIMITE.equals(a.getNivel())) {
            etiqueta = Estilo.chip("Limite da leitura", "neutro");
            borda = "borda-neutra";
        } else {
            etiqueta = Estilo.chip("Para entender", "ok");
            borda = "borda-ok";
        }
        HBox topo = new HBox(10, etiqueta, Estilo.titulo(a.getTitulo()));
        topo.setAlignment(Pos.CENTER_LEFT);
        VBox cartao = Estilo.cartao(topo, Estilo.texto(a.getFrase()), Estilo.discreto(a.getEvidencia()));
        cartao.getStyleClass().add(borda);
        return cartao;
    }
}
