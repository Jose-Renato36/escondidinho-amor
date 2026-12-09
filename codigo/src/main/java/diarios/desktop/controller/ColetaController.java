package diarios.desktop.controller;

import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.coleta.EstadoFonte;
import diarios.coleta.Rodada;
import diarios.desktop.Aba;
import diarios.desktop.Tabelas;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/**
 * Controller da coleta. A coleta roda em outra thread (a da Aplicacao); aqui um Timeline
 * pergunta de tempo em tempo "ainda ocupado?" para atualizar a tela e avisar quando acabar.
 */
public class ColetaController implements Aba {

    @FXML private ScrollPane raiz;
    @FXML private Spinner<Integer> dias;
    @FXML private Button botaoColetar;
    @FXML private CheckBox refazer;
    @FXML private HBox andamento;
    @FXML private ProgressBar barra;
    @FXML private Label progresso;
    @FXML private Label acompanhados;
    @FXML private TextField busca;
    @FXML private Button botaoDescobrir;
    @FXML private TableView<EstadoFonte> fontes;
    @FXML private TableColumn<EstadoFonte, EstadoFonte> colunaMarcar;
    @FXML private TableColumn<EstadoFonte, String> colunaMunicipio;
    @FXML private TableColumn<EstadoFonte, String> colunaSituacao;
    @FXML private TableColumn<EstadoFonte, String> colunaUltima;
    @FXML private TableColumn<EstadoFonte, String> colunaGuardados;
    @FXML private TableColumn<EstadoFonte, String> colunaObservacao;
    @FXML private ListView<String> historico;

    private final ObservableList<EstadoFonte> todas = FXCollections.observableArrayList();
    private final FilteredList<EstadoFonte> filtradas = new FilteredList<>(todas, f -> true);
    private Aplicacao app;
    private Runnable aoTerminar;
    private boolean estavaOcupado = false;
    private Timeline relogio;

    @FXML
    private void initialize() {
        dias.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, Aplicacao.DIAS_MAXIMO, 7));
        andamento.visibleProperty().bind(progresso.textProperty().isNotEmpty().or(barra.visibleProperty()));
        for (Node parte : List.of(barra, andamento)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        busca.textProperty().addListener((o, antes, agora) -> filtrar());
        montarTabela();

        // o relogio so roda enquanto ha busca: parado, o programa nao gasta processador
        relogio = new Timeline(new KeyFrame(Duration.millis(500), e -> verificar()));
        relogio.setCycleCount(Animation.INDEFINITE);
    }

    /** @param aoTerminar o que a janela faz quando uma busca acaba */
    public void iniciar(Aplicacao app, Runnable aoTerminar) {
        this.app = app;
        this.aoTerminar = aoTerminar;
    }

    private void montarTabela() {
        colunaMarcar.setCellValueFactory(v -> new SimpleObjectProperty<>(v.getValue()));
        colunaMarcar.setComparator((a, b) -> Boolean.compare(b.isLigada(), a.isLigada()));
        colunaMarcar.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(EstadoFonte f, boolean vazio) {
                super.updateItem(f, vazio);
                if (vazio || f == null) {
                    setGraphic(null);
                    return;
                }
                CheckBox caixa = new CheckBox();
                caixa.setSelected(f.isLigada());
                caixa.setAccessibleText("Acompanhar " + f.getMunicipio().getNome());
                caixa.setOnAction(e -> {
                    app.alternarFonte(f.getMunicipio().getCodigo());
                    contar();
                });
                setGraphic(caixa);
                setAlignment(Pos.CENTER);
            }
        });
        Tabelas.ligarTexto(colunaMunicipio,
                f -> f.getMunicipio().getNome() + " (" + f.getMunicipio().getUf() + ")");
        Tabelas.ligarTexto(colunaSituacao, f -> Rotulos.statusDaFonte(f.getStatus()));
        Tabelas.ligarTexto(colunaUltima, f -> f.getUltimaTentativa().equals("-")
                ? "nunca" : Rotulos.dataHora(f.getUltimaTentativa()));
        Tabelas.ligarTexto(colunaGuardados, f -> String.valueOf(f.getDiariosNoAcervo()));
        Tabelas.ligarTexto(colunaObservacao, f -> Rotulos.motivoDaFalha(f.getMotivo()));
        SortedList<EstadoFonte> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(fontes.comparatorProperty());
        fontes.setItems(ordenadas);
    }

    @FXML
    private void buscarAgora() {
        progresso.setText("");
        if (!app.coletarEmSegundoPlano(dias.getValue(), refazer.isSelected())) {
            progresso.setText("Já existe uma busca em andamento.");
        }
        acompanhar();
    }

    @FXML
    private void procurarMunicipios() {
        app.descobrirEmSegundoPlano();
        acompanhar();
    }

    private void acompanhar() {
        verificar();
        relogio.play();
    }

    /** Vindo do filtro: mostra so os municipios daquele estado. */
    public void mostrarEstado(String uf) {
        busca.setText(uf == null ? "" : uf);
        filtrar();
    }

    @FXML
    private void marcarTodos() {
        ligarTodas(true);
    }

    @FXML
    private void desmarcarTodos() {
        ligarTodas(false);
    }

    private void ligarTodas(boolean ligar) {
        app.ligarTodas(ligar);
        fontes.refresh();
        contar();
    }

    private void filtrar() {
        String palavra = busca.getText().trim().toLowerCase();
        filtradas.setPredicate(f -> palavra.isEmpty()
                || f.getMunicipio().getNome().toLowerCase().contains(palavra)
                || f.getMunicipio().getUf().toLowerCase().equals(palavra));
    }

    private void contar() {
        int n = app.getFontes().ligadas().size();
        acompanhados.setText(n == 0 ? "Nenhum município marcado: marque ao menos um para buscar."
                : Rotulos.plural(n, "município marcado", "municípios marcados"));
        botaoColetar.setDisable(n == 0 || app.isOcupado());
    }

    private void verificar() {
        boolean ocupado = app.isOcupado();
        botaoDescobrir.setDisable(ocupado);
        botaoColetar.setDisable(ocupado || app.getFontes().ligadas().isEmpty());
        barra.setVisible(ocupado);
        barra.setProgress(ocupado ? ProgressBar.INDETERMINATE_PROGRESS : 0);
        if (ocupado) {
            progresso.setText(app.getProgresso().isEmpty() ? "Trabalhando…" : app.getProgresso() + "…");
        } else if (estavaOcupado) {
            progresso.setText(resultado(app.getUltimaRodada()));
            aoTerminar.run();
        }
        estavaOcupado = ocupado;
        if (!ocupado) {
            relogio.stop();
        }
    }

    /** Diz em uma frase o que a busca trouxe, inclusive quando nao trouxe nada. */
    private static String resultado(Rodada r) {
        if (r == null) {
            return "Terminou.";
        }
        if (r.getTipo().equals("descoberta")) {
            return "Terminou: " + r.getObservacao() + ".";
        }
        String frase = "Terminou: " + Rotulos.plural(r.baixados(), "diário novo", "diários novos");
        if (r.falhas() > 0) {
            frase += ", " + Rotulos.plural(r.falhas(), "falha", "falhas") + " (veja a coluna Observação)";
        } else if (r.baixados() == 0) {
            frase += ". Pode não ter havido edição no período: tente mais dias";
        }
        return frase + ".";
    }

    @Override
    public String getTitulo() {
        return "Buscar diários";
    }

    @Override
    public String getDescricao() {
        return "Baixe novas publicações dos municípios que interessam.";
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
        List<EstadoFonte> lista = new ArrayList<>(app.getFontes().todas());
        // os marcados e os que ja tem diario primeiro: e o que a pessoa procura
        lista.sort((a, b) -> {
            int marcados = Boolean.compare(b.isLigada(), a.isLigada());
            return marcados != 0 ? marcados : Integer.compare(b.getDiariosNoAcervo(), a.getDiariosNoAcervo());
        });
        todas.setAll(lista);
        fontes.refresh();
        contar();

        historico.getItems().clear();
        for (Rodada r : app.rodadasRecentes()) {
            historico.getItems().add(Rotulos.dataHora(r.getInicio()) + "  ·  "
                    + (r.getTipo().equals("descoberta") ? "procura de municípios" : "busca de "
                    + Rotulos.data(r.getDesde()) + " a " + Rotulos.data(r.getAte()) + ": "
                    + r.baixados() + " baixados, " + r.falhas() + " falhas")
                    + (r.getObservacao() == null || r.getObservacao().isEmpty() ? "" : "  ·  " + r.getObservacao()));
        }
    }
}
