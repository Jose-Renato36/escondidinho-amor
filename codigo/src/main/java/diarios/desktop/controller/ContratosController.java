package diarios.desktop.controller;

import atlantafx.base.theme.Styles;
import diarios.analise.Prova;
import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.desktop.Tabelas;
import diarios.empresas.Cnpj;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.persistencia.ExportadorCsv;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;

/**
 * Controller da tela Contratos (o "C" do MVC).
 * A tela esta em contratos.fxml e os dados em Contrato; aqui fica o que acontece:
 * preencher a lista, filtrar, mostrar o contrato escolhido e exportar.
 */
public class ContratosController implements Aba {

    // cada campo @FXML recebe o componente que tem o mesmo fx:id no contratos.fxml
    @FXML private SplitPane raiz;
    @FXML private TextField busca;
    @FXML private Label total;
    @FXML private TableView<Contrato> tabela;
    @FXML private TableColumn<Contrato, String> colunaEmpresa;
    @FXML private TableColumn<Contrato, BigDecimal> colunaValor;
    @FXML private TableColumn<Contrato, String> colunaData;
    @FXML private TableColumn<Contrato, String> colunaMunicipio;
    @FXML private VBox nadaEscolhido;
    @FXML private VBox ficha;
    @FXML private Label nome;
    @FXML private Label valor;
    @FXML private Label cnpj;
    @FXML private Label municipio;
    @FXML private Label publicadoEm;
    @FXML private Label processo;
    @FXML private VBox avisoRepetida;
    @FXML private VBox outrasPublicacoes;
    @FXML private Label comoFoiLido;
    @FXML private Label semTrecho;
    @FXML private TextFlow trecho;
    @FXML private Label avisoSemNome;

    private final ObservableList<Contrato> todos = FXCollections.observableArrayList();
    private final FilteredList<Contrato> filtrados = new FilteredList<>(todos, c -> true);
    private Acervo acervo;
    private Navegador navegador;

    /** O FXMLLoader chama sozinho, depois de preencher os campos @FXML. */
    @FXML
    private void initialize() {
        Tabelas.ligarDuasLinhas(colunaEmpresa, this::nomeDe, c -> "CNPJ " + c.getCnpj());
        Tabelas.ligarReais(colunaValor, Contrato::getValor);
        Tabelas.ligarData(colunaData, Contrato::getData);
        Tabelas.ligarTexto(colunaMunicipio, c -> Rotulos.municipio(c.getMunicipio()));

        SortedList<Contrato> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenados);
        tabela.getSortOrder().add(colunaValor);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, antes, agora) -> mostrar(agora));

        // binding: o total se refaz sozinho sempre que a lista filtrada muda
        total.textProperty().bind(Bindings.createStringBinding(this::resumo, filtrados));
        Estilo.aoDigitar(busca, this::filtrar);

        // o que esta escondido tambem nao ocupa espaco
        for (Node parte : List.of(nadaEscolhido, ficha, avisoRepetida, semTrecho, trecho, avisoSemNome)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        mostrar(null);
    }

    /** Entrega ao controller o que o FXML nao tem como saber: os dados e os caminhos entre telas. */
    public void iniciar(Acervo acervo, Navegador navegador) {
        this.acervo = acervo;
        this.navegador = navegador;
    }

    @Override
    public String getTitulo() {
        return "Contratos";
    }

    @Override
    public String getDescricao() {
        return "Quem foi contratado, por quanto, e o trecho do diário que mostra isso.";
    }

    @Override
    public Node getConteudo() {
        return raiz;
    }

    @Override
    public void focarBusca() {
        busca.requestFocus();
    }

    @Override
    public void atualizar() {
        todos.setAll(acervo.visao().getPainel().getContratos());
        filtrar();
        tabela.sort();
        if (tabela.getSelectionModel().getSelectedItem() == null && !tabela.getItems().isEmpty()) {
            tabela.getSelectionModel().select(0);
        }
    }

    /** Vindo de outra tela: limpa os filtros para o contrato aparecer e o seleciona. */
    public void selecionar(Contrato contrato) {
        limparBusca();
        tabela.getSelectionModel().select(contrato);
        tabela.scrollTo(contrato);
    }

    @FXML
    private void limparBusca() {
        busca.clear();
        filtrar();
    }

    private void filtrar() {
        String palavra = Extrator.semAcento(busca.getText().trim().toLowerCase());
        String digitos = Cnpj.somenteDigitos(palavra);
        filtrados.setPredicate(c ->
                palavra.isEmpty()
                    || Extrator.semAcento(nomeDe(c).toLowerCase()).contains(palavra)
                    || (digitos.length() >= 4 && Cnpj.somenteDigitos(c.getCnpj()).contains(digitos)));
    }

    private String resumo() {
        BigDecimal soma = BigDecimal.ZERO;
        for (Contrato c : filtrados) {
            soma = soma.add(c.getValor());
        }
        return Rotulos.plural(filtrados.size(), "contratação", "contratações")
                + "  ·  " + Contrato.formatarReal(soma);
    }

    private String nomeDe(Contrato c) {
        return acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada());
    }

    /** Preenche a ficha da direita; sem contrato, mostra o convite para escolher um. */
    private void mostrar(Contrato c) {
        nadaEscolhido.setVisible(c == null);
        ficha.setVisible(c != null);
        if (c == null) {
            return;
        }
        nome.setText(nomeDe(c));
        valor.setText(Contrato.formatarReal(c.getValor()));
        cnpj.setText(c.getCnpj() + (Cnpj.valido(c.getCnpj()) ? "" : "  (número inválido)"));
        municipio.setText(Rotulos.municipio(c.getMunicipio()));
        publicadoEm.setText(Rotulos.data(c.getData()));
        processo.setText(c.getProcesso().equals("-") ? "não identificado" : c.getProcesso());
        avisoSemNome.setVisible(nomeDe(c).equals(Rotulos.SEM_NOME));
        mostrarOutrasPublicacoes(c);
        mostrarProva(c);
    }

    private void mostrarOutrasPublicacoes(Contrato c) {
        avisoRepetida.setVisible(!c.getOutrasPublicacoes().isEmpty());
        outrasPublicacoes.getChildren().clear();
        for (String outra : c.getOutrasPublicacoes()) {
            Hyperlink link = new Hyperlink("Ver também: " + Rotulos.ato(outra));
            link.setOnAction(e -> navegador.abrirAtos(outra));
            outrasPublicacoes.getChildren().add(link);
        }
    }

    /** O trecho do diario, com o CNPJ e o valor em destaque. */
    private void mostrarProva(Contrato c) {
        comoFoiLido.setText("CNPJ e valor em destaque. Como o valor foi lido: " + c.getComoFoiLido() + ".");
        Ato ato = acervo.ato(c.getIdentidadeAto());
        Diario diario = ato == null ? null : acervo.diarioDe(ato);
        Prova prova = diario == null ? null : Prova.de(diario, c);

        trecho.getChildren().clear();
        semTrecho.setVisible(prova == null);
        trecho.setVisible(prova != null);
        if (prova == null) {
            return;
        }
        int cursor = 0;
        trecho.getChildren().add(pedaco("… ", false));
        for (int[] marca : prova.getMarcas()) {
            trecho.getChildren().add(pedaco(prova.getTrecho().substring(cursor, marca[0]), false));
            trecho.getChildren().add(pedaco(prova.getTrecho().substring(marca[0], marca[1]), true));
            cursor = marca[1];
        }
        trecho.getChildren().add(pedaco(prova.getTrecho().substring(cursor) + " …", false));
    }

    private static Text pedaco(String texto, boolean destacado) {
        Text t = new Text(texto);
        t.getStyleClass().add(destacado ? "trecho-destaque" : "trecho");
        if (destacado) {
            t.getStyleClass().add(Styles.TEXT_BOLD);
        }
        return t;
    }

    @FXML
    private void verAto() {
        navegador.abrirAtos(tabela.getSelectionModel().getSelectedItem().getIdentidadeAto());
    }

    @FXML
    private void verEmpresa() {
        navegador.abrirEmpresas(tabela.getSelectionModel().getSelectedItem().getCnpj());
    }

    @FXML
    private void exportar() {
        FileChooser escolha = new FileChooser();
        escolha.setTitle("Exportar contratos");
        escolha.setInitialFileName("contratos.csv");
        escolha.getExtensionFilters().add(new FileChooser.ExtensionFilter("Planilha CSV", "*.csv"));
        File destino = escolha.showSaveDialog(raiz.getScene().getWindow());
        if (destino == null) {
            return;
        }
        List<String[]> linhas = new ArrayList<>();
        for (Contrato c : tabela.getItems()) {
            linhas.add(new String[] {Rotulos.municipio(c.getMunicipio()), Rotulos.data(c.getData()),
                nomeDe(c), c.getCnpj(),
                String.format(Locale.forLanguageTag("pt-BR"), "%.2f", c.getValor()),
                c.getProcesso(), Rotulos.ato(c.getIdentidadeAto())});
        }
        try {
            ExportadorCsv.escrever(destino.toPath(), new String[] {"município", "data", "empresa",
                "cnpj", "valor", "processo", "ato"}, linhas);
            avisar(Alert.AlertType.INFORMATION, "Planilha salva",
                    Rotulos.plural(linhas.size(), "contratação salva", "contratações salvas") + " em\n" + destino);
        } catch (IOException e) {
            avisar(Alert.AlertType.ERROR, "Não foi possível salvar",
                    "Feche o arquivo se ele estiver aberto no Excel e tente de novo.\n\n" + e.getMessage());
        }
    }

    private static void avisar(Alert.AlertType tipo, String titulo, String texto) {
        Alert aviso = new Alert(tipo, texto);
        aviso.setTitle(titulo);
        aviso.setHeaderText(titulo);
        aviso.showAndWait();
    }
}
