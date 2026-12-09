package diarios.desktop.controller;

import diarios.Aplicacao;
import diarios.analise.Assunto;
import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Tabelas;
import diarios.etapas.Privacidade;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** Controller da tela Atos publicados: busca e filtros, e o detalhe do ato escolhido. */
public class AtosController implements Aba {

    private static final String TODOS_ASSUNTOS = "Todos os assuntos";
    private static final String TODAS_SITUACOES = "Qualquer situação";

    @FXML private SplitPane raiz;
    @FXML private TextField busca;
    @FXML private ComboBox<String> assunto;
    @FXML private ComboBox<String> situacao;
    @FXML private Label contagem;
    @FXML private TableView<Ato> tabela;
    @FXML private TableColumn<Ato, String> colunaPublicacao;
    @FXML private TableColumn<Ato, String> colunaAssunto;
    @FXML private TableColumn<Ato, String> colunaSituacao;
    @FXML private VBox nadaEscolhido;
    @FXML private VBox detalhe;
    @FXML private Label titulo;
    @FXML private FlowPane etiquetas;
    @FXML private Label resumo;
    @FXML private TextArea textoOriginal;
    @FXML private VBox dados;
    @FXML private Label porQue;
    @FXML private Label explicacao;
    @FXML private Label motivo;

    private final ObservableList<Ato> todos = FXCollections.observableArrayList();
    private final FilteredList<Ato> filtrados = new FilteredList<>(todos, a -> true);
    private Aplicacao app;
    private Acervo acervo;

    @FXML
    private void initialize() {
        assunto.setItems(FXCollections.observableArrayList(TODOS_ASSUNTOS,
                Rotulos.assunto(Assunto.CONTRATACAO), Rotulos.assunto(Assunto.LICITACAO),
                Rotulos.assunto(Assunto.PESSOAL), Rotulos.assunto(Assunto.NORMA),
                Rotulos.assunto(Assunto.ORCAMENTO), Rotulos.assunto(Assunto.NOTIFICACAO),
                Rotulos.assunto(Assunto.OUTRO)));
        situacao.setItems(FXCollections.observableArrayList(TODAS_SITUACOES,
                Rotulos.situacao(Decisao.ACEITO), Rotulos.situacao(Decisao.DUVIDOSO),
                Rotulos.situacao(Decisao.REJEITADO)));
        montarTabela();
        limparFiltros();
        Estilo.aoDigitar(busca, this::filtrar);
        assunto.valueProperty().addListener((o, antes, agora) -> filtrar());
        situacao.valueProperty().addListener((o, antes, agora) -> filtrar());

        for (Node parte : List.of(nadaEscolhido, detalhe)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        mostrar(null);
    }

    public void iniciar(Aplicacao app, Acervo acervo) {
        this.app = app;
        this.acervo = acervo;
    }

    private void montarTabela() {
        Tabelas.ligarDuasLinhas(colunaPublicacao, Ato::getTitulo,
                a -> Rotulos.municipio(a.getMunicipio()) + " · " + Rotulos.data(a.getDataDiario()));
        Tabelas.ligarTexto(colunaAssunto, a -> Rotulos.assunto(Assunto.de(a)));
        Tabelas.ligarTexto(colunaSituacao, a -> a.getDecisao().name());
        colunaSituacao.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                setGraphic(vazio || item == null ? null : Estilo.chipDaSituacao(Decisao.valueOf(item)));
            }
        });
        SortedList<Ato> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenados);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, antes, agora) -> mostrar(agora));
    }

    @Override
    public String getTitulo() {
        return "Atos publicados";
    }

    @Override
    public String getDescricao() {
        return "Cada publicação do diário, com um resumo em frase simples e o texto original.";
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
        List<Ato> lista = new ArrayList<>();
        for (Diario d : acervo.visao().getDiarios()) {
            lista.addAll(d.getAtos());
        }
        todos.setAll(lista);
        filtrar();
        if (tabela.getSelectionModel().getSelectedItem() == null && !tabela.getItems().isEmpty()) {
            tabela.getSelectionModel().select(0);
        }
    }

    /** Vindo de outra tela: limpa os filtros para o ato aparecer e o seleciona. */
    public void selecionar(String identidade) {
        limparFiltros();
        Ato a = acervo.ato(identidade);
        if (a != null) {
            tabela.getSelectionModel().select(a);
            tabela.scrollTo(a);
            mostrar(a);
        }
    }

    @FXML
    private void limparFiltros() {
        busca.clear();
        assunto.setValue(TODOS_ASSUNTOS);
        situacao.setValue(TODAS_SITUACOES);
        filtrar(); // na hora: quem chamou vai procurar o ato na lista
    }

    private void filtrar() {
        String[] palavras = Extrator.semAcento(busca.getText().trim().toLowerCase()).split("\\s+");
        String sobre = assunto.getValue();
        String leitura = situacao.getValue();
        filtrados.setPredicate(a ->
                (sobre == null || TODOS_ASSUNTOS.equals(sobre) || sobre.equals(Rotulos.assunto(Assunto.de(a))))
                && (leitura == null || TODAS_SITUACOES.equals(leitura)
                    || leitura.equals(Rotulos.situacao(a.getDecisao())))
                && temTodas(a, palavras));
        contagem.setText("Mostrando " + filtrados.size() + " de " + Rotulos.plural(todos.size(), "ato", "atos"));
    }

    /** Sem diferenca de acento ou maiuscula, e com todas as palavras digitadas, em qualquer ordem. */
    private static boolean temTodas(Ato a, String[] palavras) {
        for (String p : palavras) {
            if (!p.isEmpty() && !a.getTextoDeBusca().contains(p)) {
                return false;
            }
        }
        return true;
    }

    private void mostrar(Ato a) {
        nadaEscolhido.setVisible(a == null);
        detalhe.setVisible(a != null);
        if (a == null) {
            return;
        }
        titulo.setText(Privacidade.mascararCpf(a.getTitulo()));
        etiquetas.getChildren().setAll(
                Estilo.chipDaSituacao(a.getDecisao()),
                Estilo.chip(Rotulos.tipoDeAto(a.getEspecie()), "neutro"),
                Estilo.chip(Rotulos.assunto(Assunto.de(a)), "neutro"));
        resumo.setText(app.leitor().ler(a, a.getDataDiario()));
        textoOriginal.setText(Privacidade.mascararCpf(a.getTexto()));
        mostrarDados(a);
        porQue.setText("Por que \"" + Rotulos.situacao(a.getDecisao()) + "\"?");
        explicacao.setText(Rotulos.explicacao(a.getDecisao()));
        motivo.setText("Neste ato: " + a.getMotivo() + ".");
    }

    /** Os dados agrupados por tipo, cada um com o trecho de onde saiu: a prova de que nao foi inventado. */
    private void mostrarDados(Ato a) {
        Diario dono = acervo.diarioDe(a);
        dados.getChildren().clear();
        for (TipoFato tipo : TipoFato.values()) {
            List<Fato> fatos = a.getFatosDoTipo(tipo);
            if (fatos.isEmpty()) {
                continue;
            }
            VBox lista = new VBox(8);
            for (Fato f : fatos) {
                String texto = tipo == TipoFato.REFERENCIA ? Rotulos.norma(f.getValor()) : f.getValor();
                Label v = Estilo.texto(texto);
                v.getStyleClass().add("ficha-valor");
                lista.getChildren().add(v);
                if (dono != null) {
                    lista.getChildren().add(Estilo.discreto("…"
                            + Privacidade.mascararCpf(f.provar(dono.getTextoLimpo(), 60)) + "…"));
                }
            }
            TitledPane grupo = new TitledPane(Rotulos.tipoDeFato(tipo) + " (" + fatos.size() + ")", lista);
            grupo.setExpanded(tipo == TipoFato.VALOR || tipo == TipoFato.CNPJ);
            grupo.setAnimated(false);
            dados.getChildren().add(grupo);
        }
        if (dados.getChildren().isEmpty()) {
            dados.getChildren().add(Estilo.discreto("Nenhum dado encontrado neste ato."));
        }
    }
}
