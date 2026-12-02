package diarios.desktop;

import diarios.analise.Rotulos;
import diarios.modelo.Acao;
import diarios.modelo.Relacao;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Quem altera, revoga, prorroga ou cita qual norma. Por padrao so mostra o que muda alguma coisa. */
public class AbaNormas implements Aba {

    private static final String TITULO = "Leis e decretos";
    private static final String MUDANCAS = "O que muda (altera, revoga, prorroga)";
    private static final String CITACOES = "Só citações";
    private static final String TUDO = "Tudo";

    private final Acervo acervo;
    private final ObservableList<Relacao> todas = FXCollections.observableArrayList();
    private final FilteredList<Relacao> filtradas = new FilteredList<>(todas, r -> true);
    private final TableView<Relacao> tabela = new TableView<>();
    private final TextField busca = Estilo.busca("Buscar norma, por exemplo: decreto 19524");
    private final ComboBox<String> tipo = new ComboBox<>();
    private final Label contagem = new Label();
    private final Node conteudo;

    AbaNormas(Acervo acervo, Navegador navegador) {
        this.acervo = acervo;

        tipo.setItems(FXCollections.observableArrayList(MUDANCAS, CITACOES, TUDO));
        tipo.setValue(MUDANCAS);
        Estilo.aoDigitar(busca, this::filtrar);
        tipo.valueProperty().addListener((o, a, b) -> filtrar());
        contagem.getStyleClass().add("sub");
        VBox barra = new VBox(8, new HBox(8, busca, tipo), contagem);
        barra.setPadding(new Insets(12));

        Tabelas.preparar(tabela, Estilo.vazio("Nenhuma norma encontrada",
                "Escolha \"Tudo\" para ver também as normas apenas citadas.", null));
        TableColumn<Relacao, String> origem = Tabelas.texto("Publicação", 420, r -> Rotulos.ato(r.getOrigem()));
        TableColumn<Relacao, String> acao = Tabelas.texto("O que faz", 110, r -> Rotulos.acao(r.getAcao()));
        acao.setMinWidth(100);
        TableColumn<Relacao, String> alvo = Tabelas.texto("Norma atingida", 260, r -> Rotulos.norma(r.getAlvo()));
        tabela.getColumns().addAll(java.util.List.of(origem, acao, alvo));
        SortedList<Relacao> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenadas);
        Tabelas.aoAbrir(tabela, r -> navegador.abrirAtos(r.getOrigem()));

        HBox rodape = new HBox(12, Estilo.discreto("Dê dois cliques numa linha para ler a publicação."),
                Estilo.botao("Abrir a publicação", () -> {
                    Relacao r = tabela.getSelectionModel().getSelectedItem();
                    if (r != null) {
                        navegador.abrirAtos(r.getOrigem());
                    }
                }));
        rodape.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        rodape.setPadding(new Insets(10, 12, 10, 12));
        rodape.getChildren().get(1).disableProperty()
                .bind(tabela.getSelectionModel().selectedItemProperty().isNull());

        VBox.setVgrow(tabela, Priority.ALWAYS);
        conteudo = new VBox(barra, tabela, rodape);
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Quais normas foram alteradas, revogadas ou prorrogadas, e por qual publicação.";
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
}
