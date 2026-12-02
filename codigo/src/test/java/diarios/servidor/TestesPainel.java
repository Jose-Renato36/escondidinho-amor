package diarios.servidor;

import diarios.Aplicacao;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O painel no navegador, pedido por pedido, num servidor local de verdade. */
class TestesPainel {

    private static Servidor servidor;
    private static final HttpClient CLIENTE = HttpClient.newHttpClient();

    @BeforeAll
    static void subir() throws Exception {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
        Aplicacao app = new Aplicacao();
        app.processarPasta();
        servidor = new Servidor(app, diarios.persistencia.Banco.emMemoria());
        assertTrue(servidor.iniciar(0));
    }

    @AfterAll
    static void descer() {
        servidor.parar();
    }

    @Test
    @DisplayName("toda pagina do menu abre")
    void paginasAbrem() throws Exception {
        for (String caminho : new String[] {"/", "/contratos", "/empresas", "/atos", "/normas", "/graficos",
                "/buscar", "/ajuda", "/estilo.css", "/app.js"}) {
            assertEquals(200, pedir(caminho).statusCode(), caminho);
        }
        assertEquals(404, pedir("/nao-existe").statusCode());
    }

    @Test
    @DisplayName("o filtro do endereco vale para a pagina e e levado nos links")
    void filtroPeloEndereco() throws Exception {
        String recife = pedir("/contratos?uf=PE").body();
        assertTrue(recife.contains("Recife"));
        assertFalse(recife.contains("19.147.579/0001-48"), "empresa de Minas nao aparece em Pernambuco");
        assertTrue(recife.contains("href=\"/empresas?uf=PE\""), "o menu mantem o filtro");
        assertTrue(pedir("/?uf=SP").body().contains("Nenhum diário guardado para São Paulo"));
        assertTrue(pedir("/?tipo=mes").body().contains("Setembro de 2026"));
    }

    @Test
    @DisplayName("busca sem acento, prova do contrato e planilha")
    void buscaProvaEPlanilha() throws Exception {
        String pagina = pedir("/contratos?q=concentrica").body();
        assertTrue(pagina.contains("1 contratação"));
        assertTrue(pagina.contains("<mark>19.147.579/0001-48</mark>"), "CNPJ destacado no trecho");
        HttpResponse<String> csv = pedir("/contratos.csv?q=concentrica");
        assertTrue(csv.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertEquals(2, csv.body().trim().split("\r\n").length);
    }

    @Test
    @DisplayName("o texto digitado nunca vira HTML")
    void textoDigitadoEEscapado() throws Exception {
        String pagina = pedir("/atos?q=%3Cscript%3Ealert(1)%3C%2Fscript%3E").body();
        assertFalse(pagina.contains("<script>alert"));
        assertTrue(pagina.contains("&lt;script&gt;"));
    }

    @Test
    @DisplayName("outro site nao consegue mandar o programa agir")
    void recusaPedidoDeFora() throws Exception {
        HttpRequest deFora = HttpRequest.newBuilder(endereco("/fontes"))
                .header("Origin", "http://exemplo.invalido")
                .POST(HttpRequest.BodyPublishers.ofString("ligar=nao")).build();
        assertEquals(403, CLIENTE.send(deFora, HttpResponse.BodyHandlers.ofString()).statusCode());
        assertFalse(Servidor.enderecoLocal("exemplo.invalido:8080"));
        assertEquals("/", Servidor.destinoSeguro("//outro.site"));
        assertEquals("/atos?uf=PE", Servidor.destinoSeguro("/atos?uf=PE"));
    }

    @Test
    @DisplayName("janela e navegador leem o mesmo glossario")
    void glossarioCompartilhado() {
        assertTrue(PaginaAjuda.lerGlossario().size() > 10);
        assertTrue(TestesPainel.class.getResource("/diarios/glossario.txt") != null);
        assertTrue(TestesPainel.class.getResource("/diarios/web/estilo.css") != null);
    }

    private static URI endereco(String caminho) {
        return URI.create("http://localhost:" + servidor.getPorta() + caminho);
    }

    private static HttpResponse<String> pedir(String caminho) throws IOException, InterruptedException {
        return CLIENTE.send(HttpRequest.newBuilder(endereco(caminho)).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
