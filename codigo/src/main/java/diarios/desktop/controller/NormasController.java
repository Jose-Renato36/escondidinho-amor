package diarios.desktop.controller;

import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.desktop.Tabelas;
import diarios.modelo.Acao;
import diarios.modelo.Relacao;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Controller da tela Leis e decretos. Por padrao so mostra o que muda alguma coisa. */
public class NormasController implements Aba {

    private static final String MUDANCAS = "O que muda (altera, revoga, prorroga)";
    private static final String CITACOES = "Só citações";
    private static final String TUDO = "Tudo";

    @FXML private VBox raiz;
    @FXML private TextField busca;
    @FXML private ComboBox<String> tipo;
    @FXML private Label contagem;
    @FXML private TableView<Relacao> tabela;
    @FXML private TableColumn<Relacao, String> colunaPublicacao;
    @FXML private TableColumn<Relacao, String> colunaAcao;
    @FXML private TableColumn<Relacao, String> colunaNorma;
    @FXML private Button botaoAbrir;

    private final ObservableList<Relacao> todas = FXCollections.observableArrayList();
    private final FilteredList<Relacao> filtradas = new FilteredList<>(todas, r -> true);
    private Acervo acervo;
    private Navegador navegador;

    @FXML
    private void initialize() {
        tipo.setItems(FXCollections.observableArrayList(MUDANCAS, CITACOES, TUDO));
        tipo.setValue(MUDANCAS);
        Estilo.aoDigitar(busca, this::filtrar);
        tipo.valueProperty().addListener((o, antes, agora) -> filtrar());

        Tabelas.ligarTexto(colunaPublicacao, r -> Rotulos.ato(r.getOrigem()));
        Tabelas.ligarTexto(colunaAcao, r -> Rotulos.acao(r.getAcao()));
        Tabelas.ligarTexto(colunaNorma, r -> Rotulos.norma(r.getAlvo()));
        SortedList<Relacao> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenadas);
        Tabelas.aoAbrir(tabela, r -> navegador.abrirAtos(r.getOrigem()));

        // sem linha escolhida, o botao fica desligado
        botaoAbrir.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
    }

    public void iniciar(Acervo acervo, Navegador navegador) {
        this.acervo = acervo;
        this.navegador = navegador;
    }

    @Override
    public String getTitulo() {
        return "Leis e decretos";
    }

    @Override
    public String getDescricao() {
        return "Quais normas foram alteradas, revogadas ou prorrogadas, e por qual publicação.";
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
        todas.setAll(acervo.visao().getGrafo().getArestas());
        filtrar();
    }

    private void filtrar() {
        String palavra = busca.getText().trim().toLowerCase().replace("nº ", "").replace("n° ", "");
        String escolhido = tipo.getValue();
        filtradas.setPredicate(r -> {
            boolean citacao = r.getAcao() == Acao.CITA;
            boolean doTipo = TUDO.equals(escolhido) || (CITACOES.equals(escolhido) == citacao);
            String legivel = (Rotulos.norma(r.getAlvo()) + " " + Rotulos.ato(r.getOrigem()))
                    .toLowerCase().replace("nº ", "");
            return doTipo && (palavra.isEmpty() || legivel.contains(palavra));
        });
        contagem.setText(Rotulos.plural(filtradas.size(), "ligação entre normas", "ligações entre normas"));
    }

    @FXML
    private void abrirPublicacao() {
        Relacao r = tabela.getSelectionModel().getSelectedItem();
        if (r != null) {
            navegador.abrirAtos(r.getOrigem());
        }
    }
}
