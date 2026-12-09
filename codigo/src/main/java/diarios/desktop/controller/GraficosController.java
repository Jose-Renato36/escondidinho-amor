package diarios.desktop.controller;

import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.persistencia.Banco;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Controller dos graficos, alimentados por consultas SQL no banco (GROUP BY). */
public class GraficosController implements Aba {

    private static final int FORNECEDORES_NO_GRAFICO = 8;

    @FXML private ScrollPane raiz;
    @FXML private VBox semDados;
    @FXML private Label tituloSemDados;
    @FXML private Label textoSemDados;
    @FXML private Button botaoBuscar;
    @FXML private VBox graficos;
    @FXML private VBox barrasDeMunicipio;
    @FXML private VBox barrasDeEmpresa;
    @FXML private GridPane faixa;
    @FXML private GridPane legenda;

    private Banco banco;
    private Acervo acervo;
    private Navegador navegador;

    @FXML
    private void initialize() {
        for (Node parte : List.of(semDados, botaoBuscar, graficos)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        semDados.setVisible(false);
        graficos.setVisible(false);
    }

    public void iniciar(Banco banco, Acervo acervo, Navegador navegador) {
        this.banco = banco;
        this.acervo = acervo;
        this.navegador = navegador;
    }

    @Override
    public String getTitulo() {
        return "Gráficos";
    }

    @Override
    public String getDescricao() {
        return "Compare valores num relance. Passe o mouse numa barra para ver mais.";
    }

    @Override
    public Node getConteudo() {
        return raiz;
    }

    @Override
    public void atualizar() {
        try {
            List<String> onde = acervo.municipiosDaVisao();
            String de = acervo.periodo().getDe();
            String ate = acervo.periodo().getAte();
            List<Object[]> municipios = banco.valorPorMunicipio(acervo.municipiosDaVisao(), de, ate);
            if (municipios.isEmpty()) {
                avisar("Sem contratações para comparar",
                        "Mude o filtro no alto da tela ou busque mais diários.", true);
                return;
            }
            mostrarPorMunicipio(municipios);
            mostrarPorEmpresa(banco.maioresFornecedores(FORNECEDORES_NO_GRAFICO, acervo.municipiosDaVisao(), de, ate));
            mostrarQualidade(banco.atosPorDecisao(acervo.municipiosDaVisao(), de, ate));
            semDados.setVisible(false);
            graficos.setVisible(true);
        } catch (SQLException e) {
            avisar("Não consegui montar os gráficos",
                    "Feche o programa, abra de novo e tente outra vez. Detalhe: " + e.getMessage(), false);
        }
    }

    private void avisar(String titulo, String texto, boolean comBotao) {
        tituloSemDados.setText(titulo);
        textoSemDados.setText(texto);
        botaoBuscar.setVisible(comBotao);
        semDados.setVisible(true);
        graficos.setVisible(false);
    }

    private void mostrarPorMunicipio(List<Object[]> linhas) {
        barrasDeMunicipio.getChildren().clear();
        double maior = numero(linhas.get(0)[1]);
        for (Object[] linha : linhas) {
            int quantas = (int) numero(linha[2]);
            barrasDeMunicipio.getChildren().add(Estilo.barra(Rotulos.municipio(String.valueOf(linha[0])),
                    Contrato.formatarReal(BigDecimal.valueOf(numero(linha[1]))), numero(linha[1]) / maior,
                    Rotulos.plural(quantas, "contratação", "contratações"), () -> navegador.abrirContratos(null)));
        }
    }

    private void mostrarPorEmpresa(List<Object[]> linhas) {
        barrasDeEmpresa.getChildren().clear();
        double maior = numero(linhas.get(0)[2]);
        for (Object[] linha : linhas) {
            String cnpj = String.valueOf(linha[0]);
            String lido = linha[1] == null ? null : String.valueOf(linha[1]);
            barrasDeEmpresa.getChildren().add(Estilo.barra(acervo.nomeDaEmpresa(cnpj, lido),
                    Contrato.formatarReal(BigDecimal.valueOf(numero(linha[2]))), numero(linha[2]) / maior,
                    "CNPJ " + cnpj + " · " + Rotulos.plural((int) numero(linha[3]), "contratação", "contratações"),
                    () -> navegador.abrirEmpresas(cnpj)));
        }
    }

    /** Uma barra dividida: quanto da leitura e confiavel, com a contagem escrita embaixo. */
    private void mostrarQualidade(List<Object[]> linhas) {
        faixa.getChildren().clear();
        faixa.getColumnConstraints().clear();
        legenda.getChildren().clear();
        double total = 0;
        for (Object[] linha : linhas) {
            total += numero(linha[1]);
        }
        int coluna = 0;
        for (Object[] linha : linhas) {
            Decisao d = Decisao.valueOf(String.valueOf(linha[0]));
            double parte = numero(linha[1]) * 100 / total;
            ColumnConstraints largura = new ColumnConstraints();
            largura.setPercentWidth(parte);
            faixa.getColumnConstraints().add(largura);
            Region pedaco = new Region();
            pedaco.getStyleClass().add("faixa-" + d.name().toLowerCase());
            pedaco.setPrefHeight(18);
            GridPane.setHgrow(pedaco, Priority.ALWAYS);
            faixa.add(pedaco, coluna, 0);
            legenda.add(Estilo.chipDaSituacao(d), coluna, 0);
            legenda.add(Estilo.discreto(Rotulos.plural((int) numero(linha[1]), "ato", "atos")
                    + " (" + Math.round(parte) + "%)"), coluna, 1);
            coluna++;
        }
    }

    private static double numero(Object valor) {
        return ((Number) valor).doubleValue();
    }

    @FXML
    private void buscarDiarios() {
        navegador.abrirColeta(acervo.uf());
    }
}
