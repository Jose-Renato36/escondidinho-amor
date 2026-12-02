package diarios.desktop;

import atlantafx.base.theme.Styles;
import diarios.Aplicacao;
import diarios.analise.Prova;
import diarios.analise.Rotulos;
import diarios.empresas.Cnpj;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.persistencia.ExportadorCsv;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** A lista de contratacoes a esquerda; a direita, o contrato escolhido e a prova no diario. */
public class AbaContratos implements Aba {

    private static final String TITULO = "Contratos";

    private final Aplicacao app;
    private final Acervo acervo;
    private final Navegador navegador;
    private final ObservableList<Contrato> todos = FXCollections.observableArrayList();
    private final FilteredList<Contrato> filtrados = new FilteredList<>(todos, c -> true);
    private final TableView<Contrato> tabela = new TableView<>();
    private final TextField busca = Estilo.busca("Buscar por empresa ou CNPJ");
    private final Label total = new Label();
    private final VBox ficha = new VBox(14);
    private final Node conteudo;

    AbaContratos(Aplicacao app, Acervo acervo, Navegador navegador) {
        this.app = app;
        this.acervo = acervo;
        this.navegador = navegador;

        Estilo.aoDigitar(busca, this::filtrar);
        Button exportar = Estilo.botao("Exportar planilha", this::exportar);
        Estilo.dica(exportar, "Salva a lista filtrada em um arquivo CSV, que o Excel abre.");
        HBox filtros = new HBox(8, busca, exportar);
        total.getStyleClass().add("sub");
        VBox barra = new VBox(8, filtros, total);
        barra.setPadding(new Insets(12));

        montarTabela();
        VBox.setVgrow(tabela, Priority.ALWAYS);
        VBox esquerda = new VBox(barra, tabela);

        ficha.setPadding(new Insets(18));
        ScrollPane rolagem = new ScrollPane(ficha);
        rolagem.setFitToWidth(true);

        SplitPane divisao = new SplitPane(esquerda, rolagem);
        divisao.setDividerPositions(0.58);
        conteudo = divisao;
        mostrar(null);
    }

    private void montarTabela() {
        Tabelas.preparar(tabela, Estilo.vazio("Nenhuma contratação encontrada",
                "Mude a busca ou o filtro no alto da tela.", Estilo.botao("Limpar busca", this::limparFiltros)));
        TableColumn<Contrato, String> empresa = Tabelas.duasLinhas("Empresa", 300,
                c -> acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada()),
                c -> "CNPJ " + c.getCnpj());
        TableColumn<Contrato, Double> valor = Tabelas.reais("Valor", 135, Contrato::getValor);
        TableColumn<Contrato, String> data = Tabelas.data("Data", Contrato::getData);
        TableColumn<Contrato, String> onde = Tabelas.texto("Município", 120,
                c -> Rotulos.municipio(c.getMunicipio()));
        onde.setMinWidth(115);
        tabela.getColumns().addAll(java.util.List.of(empresa, valor, data, onde));

        SortedList<Contrato> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenados);
        valor.setSortType(TableColumn.SortType.DESCENDING);
        tabela.getSortOrder().add(valor);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> mostrar(b));
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Quem foi contratado, por quanto, e o trecho do diário que mostra isso.";
    }

    @Override
    public Node getConteudo() {
        return conteudo;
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
    void selecionar(Contrato contrato) {
        limparFiltros();
        tabela.getSelectionModel().select(contrato);
        tabela.scrollTo(contrato);
    }

    private void limparFiltros() {
        busca.clear();
        filtrar();
    }

    private void filtrar() {
        String palavra = Extrator.semAcento(busca.getText().trim().toLowerCase());
        String digitos = Cnpj.somenteDigitos(palavra);
        filtrados.setPredicate(c ->
                (palavra.isEmpty()
                    || Extrator.semAcento(acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada()).toLowerCase())
                        .contains(palavra)
                    || (digitos.length() >= 4 && Cnpj.somenteDigitos(c.getCnpj()).contains(digitos))));
        double soma = 0;
        for (Contrato c : filtrados) {
            soma += c.getValor();
        }
        total.setText(Rotulos.plural(filtrados.size(), "contratação", "contratações")
                + "  ·  " + Contrato.formatarReal(soma));
    }

    private void mostrar(Contrato c) {
        ficha.getChildren().clear();
        if (c == null) {
            ficha.getChildren().add(Estilo.vazio("Escolha um contrato",
                    "Os detalhes e o trecho do diário aparecem aqui.", null));
            return;
        }
        Label nome = Estilo.texto(acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada()));
        nome.getStyleClass().add("title-4");
        Label valor = new Label(Contrato.formatarReal(c.getValor()));
        valor.getStyleClass().add("valor-grande");

        GridPane dados = new GridPane();
        dados.setHgap(16);
        dados.setVgap(6);
        int linha = 0;
        linha = linha(dados, linha, "CNPJ", c.getCnpj() + (Cnpj.valido(c.getCnpj()) ? "" : "  (número inválido)"));
        linha = linha(dados, linha, "Município", Rotulos.municipio(c.getMunicipio()));
        linha = linha(dados, linha, "Publicado em", Rotulos.data(c.getData()));
        linha(dados, linha, "Processo", c.getProcesso().equals("-") ? "não identificado" : c.getProcesso());

        FlowPane acoes = new FlowPane(8, 8,
                Estilo.botaoPrincipal("Ver o ato completo", () -> navegador.abrirAtos(c.getIdentidadeAto())),
                Estilo.botao("Ver a empresa", () -> navegador.abrirEmpresas(c.getCnpj())));

        ficha.getChildren().addAll(nome, valor, dados, acoes);
        if (!c.getOutrasPublicacoes().isEmpty()) {
            VBox aviso = Estilo.cartao(Estilo.texto("O diário publicou esta mesma compra mais de uma vez "
                    + "(por exemplo, ata e homologação). Ela é contada uma vez só."));
            for (String outra : c.getOutrasPublicacoes()) {
                javafx.scene.control.Hyperlink link = new javafx.scene.control.Hyperlink(
                        "Ver também: " + Rotulos.ato(outra));
                link.setOnAction(e -> navegador.abrirAtos(outra));
                aviso.getChildren().add(link);
            }
            ficha.getChildren().add(aviso);
        }
        ficha.getChildren().add(prova(c));
        if (acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada()).equals(Rotulos.SEM_NOME)) {
            ficha.getChildren().add(Estilo.discreto("O nome não foi lido no diário. Clique em \"Ver a empresa\" "
                    + "e consulte a Receita para descobrir o nome oficial."));
        }
    }

    private static int linha(GridPane grade, int linha, String rotulo, String valor) {
        Label r = new Label(rotulo);
        r.getStyleClass().add("ficha-rotulo");
        r.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label v = Estilo.texto(valor);
        v.getStyleClass().add("ficha-valor");
        grade.add(r, 0, linha);
        grade.add(v, 1, linha);
        GridPane.setHgrow(v, Priority.ALWAYS);
        return linha + 1;
    }

    private Node prova(Contrato c) {
        Ato ato = acervo.ato(c.getIdentidadeAto());
        Diario diario = ato == null ? null : acervo.diarioDe(ato);
        Prova prova = diario == null ? null : Prova.de(diario, c);
        VBox cartao = Estilo.cartao(Estilo.titulo("O que o diário diz"),
                Estilo.discreto("CNPJ e valor em destaque. Como o valor foi lido: " + c.getComoFoiLido() + "."));
        if (prova == null) {
            cartao.getChildren().add(Estilo.discreto("Não consegui recortar o trecho; abra o ato completo."));
            return cartao;
        }
        TextFlow texto = new TextFlow();
        texto.setLineSpacing(3);
        int cursor = 0;
        texto.getChildren().add(pedaco("… ", false));
        for (int[] marca : prova.getMarcas()) {
            texto.getChildren().add(pedaco(prova.getTrecho().substring(cursor, marca[0]), false));
            texto.getChildren().add(pedaco(prova.getTrecho().substring(marca[0], marca[1]), true));
            cursor = marca[1];
        }
        texto.getChildren().add(pedaco(prova.getTrecho().substring(cursor) + " …", false));
        cartao.getChildren().add(texto);
        return cartao;
    }

    private static Text pedaco(String texto, boolean destacado) {
        Text t = new Text(texto);
        t.getStyleClass().add(destacado ? "trecho-destaque" : "trecho");
        if (destacado) {
            t.getStyleClass().add(Styles.TEXT_BOLD);
        }
        return t;
    }

    private void exportar() {
        FileChooser escolha = new FileChooser();
        escolha.setTitle("Exportar contratos");
        escolha.setInitialFileName("contratos.csv");
        escolha.getExtensionFilters().add(new FileChooser.ExtensionFilter("Planilha CSV", "*.csv"));
        Window janela = conteudo.getScene().getWindow();
        File destino = escolha.showSaveDialog(janela);
        if (destino == null) {
            return;
        }
        ArrayList<String[]> linhas = new ArrayList<>();
        for (Contrato c : tabela.getItems()) {
            linhas.add(new String[] {Rotulos.municipio(c.getMunicipio()), Rotulos.data(c.getData()),
                acervo.nomeDaEmpresa(c.getCnpj(), c.getContratada()), c.getCnpj(),
                String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f", c.getValor()),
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
