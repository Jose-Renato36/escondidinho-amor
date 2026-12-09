package diarios;

import diarios.analise.Prova;
import diarios.analise.Rotulos;
import diarios.desktop.TamanhoDaJanela;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Set;
import java.util.TreeSet;
import javafx.fxml.FXML;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O que a interface mostra: textos legiveis, nomes limpos e a prova de cada contrato. */
class TestesInterface {

    @Test
    @DisplayName("a janela cabe na tela, inclusive num notebook com escala")
    void janelaCabeNaTela() {
        for (double[] tela : new double[][] {{1366, 720}, {1092.8, 574}, {1280, 672}, {1920, 1040}}) {
            TamanhoDaJanela t = TamanhoDaJanela.para(tela[0], tela[1]);
            assertTrue(t.getLargura() < tela[0] && t.getAltura() < tela[1], "maior que a tela");
            assertTrue(t.getLarguraMinima() <= tela[0] && t.getAlturaMinima() <= tela[1], "minimo maior que a tela");
        }
        assertTrue(TamanhoDaJanela.para(1366, 720).isMaximizada());
        assertEquals(800, TamanhoDaJanela.para(1920, 1040).getAltura(), 0.001);
    }

    @Test
    @DisplayName("valores internos viram texto de gente")
    void rotulos() {
        assertEquals("25/03/2026", Rotulos.data("2026-03-25"));
        assertEquals("30/09/2026 às 18:52", Rotulos.dataHora("2026-09-30 18:52:38"));
        assertEquals("Belo Horizonte", Rotulos.municipio("belo-horizonte"));
        assertEquals("Lei Complementar nº 116", Rotulos.norma("lei-complementar:116"));
        assertEquals("Resolução nº 028 · Belo Horizonte, 25/03/2026",
                Rotulos.ato("belo-horizonte:resolucao:028:2026-03-25"));
        assertEquals("Extrato sem número · Recife, 29/09/2026",
                Rotulos.ato("recife:extrato:s-num@163572:2026-09-29#2"));
        assertEquals("Conferir", Rotulos.situacao(Decisao.DUVIDOSO));
        assertEquals("Nome não identificado", Rotulos.empresa("(nao identificada)"));
        assertEquals("1 contrato", Rotulos.plural(1, "contrato", "contratos"));
    }

    @Test
    @DisplayName("numa lista de vencedoras cada CNPJ fica com o proprio nome")
    void nomesLimpos() {
        Aplicacao app = new Aplicacao();
        app.processarPasta();
        assertTrue(nomeDe(app, "11.292.106/0001-22").startsWith("BML COMERCIAL"));
        assertEquals("ALIANCA DISTRIBUIDORA DE MATERIAIS EM GERAL LTDA", nomeDe(app, "24.658.170/0001-26"));
        assertEquals("BEST CONEXAO E DESENVOLVIMENTO LTDA", nomeDe(app, "19.935.184/0001-00"));
        assertEquals("Millenium Comércio Serviço Ltda.", nomeDe(app, "13.008.903/0001-60"));
        assertEquals("FX COMERCIO E DISTRIBUIDORA EIRELI", nomeDe(app, "13.857.945/0001-76"));
        assertEquals("DENTAL UNIVERSO LTDA", nomeDe(app, "26.395.502/0001-52"));
        assertEquals("Biblioteca a Céu Aberto", nomeDe(app, "54.173.169/0001-72"));
        assertEquals("FL COMERCIO ATACADISTA", nomeDe(app, "34.333.903/0001-06"));
    }

    @Test
    @DisplayName("todo contrato tem um trecho do diario com o CNPJ marcado e o valor")
    void provaDeCadaContrato() {
        Aplicacao app = new Aplicacao();
        app.processarPasta();
        for (Contrato c : app.getPainel().getContratos()) {
            Prova prova = null;
            for (Diario d : app.getDiarios()) {
                for (Ato a : d.getAtos()) {
                    if (prova == null && a.getIdentidade().equals(c.getIdentidadeAto())) {
                        prova = Prova.de(d, c);
                    }
                }
            }
            assertNotNull(prova, "sem prova: " + c);
            assertTrue(prova.getMarcas().size() >= 2, "falta destacar CNPJ ou valor: " + c);
            // soma de lotes nao aparece escrita; nos outros casos o numero tem de estar no trecho
            assertTrue(c.getComoFoiLido().startsWith("soma de")
                            || prova.getTrecho().contains(Contrato.formatarReal(c.getValor()).substring(3)),
                    "trecho sem o valor: " + c);
        }
    }

    private static final String[] TELAS = {
        "janela", "filtros", "inicio", "contratos", "empresas", "atos", "normas", "graficos", "coleta", "ajuda"
    };

    /** Um nome trocado aqui so apareceria ao abrir a janela; o teste acha antes, sem tela. */
    @Test
    @DisplayName("em cada tela, os fx:id e onAction do FXML combinam com o Controller")
    void fxmlCombinaComOController() throws Exception {
        var fabrica = DocumentBuilderFactory.newInstance();
        for (String tela : TELAS) {
            try (InputStream arquivo = getClass().getResourceAsStream("/diarios/fxml/" + tela + ".fxml")) {
                assertNotNull(arquivo, "sem o arquivo " + tela + ".fxml");
                Element raiz = fabrica.newDocumentBuilder().parse(arquivo).getDocumentElement();
                Class<?> controller = Class.forName(raiz.getAttribute("fx:controller"));
                Set<String> ids = new TreeSet<>();
                NodeList elementos = raiz.getOwnerDocument().getElementsByTagName("*");
                for (int i = 0; i < elementos.getLength(); i++) {
                    Element elemento = (Element) elementos.item(i);
                    if (elemento.hasAttribute("fx:id")) {
                        ids.add(elemento.getAttribute("fx:id"));
                        // um fx:include entrega tambem o controller do arquivo incluido
                        if (elemento.getTagName().equals("fx:include")) {
                            ids.add(elemento.getAttribute("fx:id") + "Controller");
                        }
                    }
                    String acao = elemento.getAttribute("onAction");
                    if (!acao.isEmpty()) {
                        // lanca excecao se o metodo nao existir
                        controller.getDeclaredMethod(acao.substring(1));
                    }
                }
                Set<String> campos = new TreeSet<>();
                for (Field campo : controller.getDeclaredFields()) {
                    if (campo.isAnnotationPresent(FXML.class)) {
                        campos.add(campo.getName());
                    }
                }
                assertEquals(ids, campos, tela);
            }
        }
    }

    private static String nomeDe(Aplicacao app, String cnpj) {
        for (Contrato c : app.getPainel().getContratos()) {
            if (c.getCnpj().equals(cnpj)) {
                return c.getContratada();
            }
        }
        return "sem contrato";
    }
}
