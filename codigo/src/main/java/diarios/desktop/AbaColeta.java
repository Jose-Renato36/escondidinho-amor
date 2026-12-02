package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.coleta.EstadoFonte;
import diarios.coleta.Rodada;
import java.util.ArrayList;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Coleta. A coleta roda em outra thread (a da Aplicacao); aqui um Timeline pergunta de tempo
 * em tempo "ainda ocupado?" para atualizar a tela e avisar quando acabar.
 */
public class AbaColeta implements Aba {

    private static final String TITULO = "Buscar diários";

    private final Aplicacao app;
    private final Runnable aoTerminar;
    private final Node conteudo;
    private final Spinner<Integer> dias = new Spinner<>(1, Aplicacao.DIAS_MAXIMO, 7);
    private final CheckBox refazer = new CheckBox("Baixar de novo o que já tenho");
    private final Button coletar;
    private final Button descobrir;
    private final Label progresso = new Label();
    private final ProgressBar barra = new ProgressBar(0);
    private final Label acompanhados = new Label();
    private final TextField busca = Estilo.busca("Buscar município ou UF");
    private final ObservableList<EstadoFonte> todas = FXCollections.observableArrayList();
    private final FilteredList<EstadoFonte> filtradas = new FilteredList<>(todas, f -> true);
    private final TableView<EstadoFonte> fontes = new TableView<>();
    private final ListView<String> historico = new ListView<>();
    private boolean estavaOcupado = false;
    private final Timeline relogio;

    AbaColeta(Aplicacao app, Runnable aoTerminar) {
        this.app = app;
        this.aoTerminar = aoTerminar;

        coletar = Estilo.botaoPrincipal("Buscar diários agora", () -> {
            progresso.setText("");
            if (!app.coletarEmSegundoPlano(dias.getValue(), refazer.isSelected())) {
                progresso.setText("Já existe uma busca em andamento.");
            }
            acompanhar();
        });
        descobrir = Estilo.botao("Procurar mais municípios", () -> {
            app.descobrirEmSegundoPlano();
            acompanhar();
        });
        Estilo.dica(descobrir, "Pergunta ao Querido Diário quem publicou nos últimos dias e acrescenta à lista.");
        dias.setEditable(true);
        dias.setPrefWidth(85);
        Estilo.dica(refazer, "Normalmente o programa pula o período que já baixou.");

        HBox periodo = new HBox(8, new Label("Buscar os últimos"), dias, new Label("dias"));
        periodo.setAlignment(Pos.CENTER_LEFT);
        FlowPane acoes = new FlowPane(16, 8, periodo, coletar, refazer);
        acoes.setRowValignment(javafx.geometry.VPos.CENTER);
        barra.setPrefWidth(180);
        barra.setVisible(false);
        barra.managedProperty().bind(barra.visibleProperty());
        HBox andamento = new HBox(10, barra, progresso);
        andamento.setAlignment(Pos.CENTER_LEFT);
        andamento.visibleProperty().bind(progresso.textProperty().isNotEmpty().or(barra.visibleProperty()));
        andamento.managedProperty().bind(andamento.visibleProperty());

        VBox passos = Estilo.cartao(
                Estilo.titulo("1. Marque os municípios na lista   2. Escolha o período   3. Busque"),
                Estilo.discreto("Os textos vêm do Querido Diário, um projeto aberto. É preciso ter internet."),
                acoes, andamento);

        acompanhados.getStyleClass().add("ficha-valor");
        busca.textProperty().addListener((o, a, b) -> filtrar());
        HBox barraDaLista = new HBox(8, busca,
                Estilo.botao("Marcar todos", () -> marcarTodos(true)),
                Estilo.botao("Desmarcar todos", () -> marcarTodos(false)),
                descobrir);

        montarTabela();
        fontes.setPrefHeight(280);
        fontes.setMinHeight(180);
        historico.setPrefHeight(130);
        historico.setPlaceholder(Estilo.discreto("Nenhuma busca feita ainda."));
        TitledPane anteriores = new TitledPane("Buscas anteriores", historico);
        anteriores.setExpanded(false);
        anteriores.setAnimated(false);

        VBox caixa = new VBox(12, passos, acompanhados, barraDaLista, fontes, anteriores);
        caixa.setPadding(new Insets(16, 24, 16, 24));
        VBox.setVgrow(fontes, Priority.ALWAYS);
        // em tela baixa a pagina rola em vez de espremer ou cortar a lista
        ScrollPane rolagem = new ScrollPane(caixa);
        rolagem.setFitToWidth(true);
        rolagem.setFitToHeight(true);
        conteudo = rolagem;

        // o relogio so roda enquanto ha busca: parado, o programa nao gasta processador
        relogio = new Timeline(new KeyFrame(Duration.millis(500), e -> verificar()));
        relogio.setCycleCount(Animation.INDEFINITE);
    }

    private void acompanhar() {
        verificar();
        relogio.play();
    }

    /** Vindo do filtro: mostra so os municipios daquele estado. */
    void mostrarEstado(String uf) {
        busca.setText(uf == null ? "" : uf);
        filtrar();
    }

    private void montarTabela() {
        Tabelas.preparar(fontes, Estilo.vazio("Nenhum município com esse nome",
                "Use \"Procurar mais municípios\" para ampliar a lista.", null));
        TableColumn<EstadoFonte, EstadoFonte> marcar = new TableColumn<>("Acompanhar");
        marcar.setMinWidth(100);
        marcar.setMaxWidth(110);
        marcar.setCellValueFactory(v -> new SimpleObjectProperty<>(v.getValue()));
        marcar.setComparator((a, b) -> Boolean.compare(b.isLigada(), a.isLigada()));
        marcar.setCellFactory(c -> new TableCell<>() {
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
        fontes.getColumns().add(marcar);
        java.util.List<TableColumn<EstadoFonte, String>> colunas = java.util.List.of(
                Tabelas.<EstadoFonte>texto("Município", 180, f -> f.getMunicipio().getNome() + " (" + f.getMunicipio().getUf() + ")"),
                Tabelas.<EstadoFonte>texto("Situação", 150, f -> Rotulos.statusDaFonte(f.getStatus())),
                Tabelas.<EstadoFonte>texto("Última busca", 150, f -> f.getUltimaTentativa().equals("-")
                        ? "nunca" : Rotulos.dataHora(f.getUltimaTentativa())),
                Tabelas.<EstadoFonte>texto("Guardados", 100, f -> String.valueOf(f.getDiariosNoAcervo())),
                Tabelas.<EstadoFonte>texto("Observação", 260, f -> Rotulos.motivoDaFalha(f.getMotivo())));
        // larguras minimas para data e situacao nao sumirem em reticencias numa tela pequena
        int[] minimas = {150, 140, 150, 90, 120};
        for (int i = 0; i < colunas.size(); i++) {
            colunas.get(i).setMinWidth(minimas[i]);
        }
        fontes.getColumns().addAll(colunas);
        SortedList<EstadoFonte> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(fontes.comparatorProperty());
        fontes.setItems(ordenadas);
    }

    private void marcarTodos(boolean ligar) {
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
        coletar.setDisable(n == 0 || app.isOcupado());
    }

    private void verificar() {
        boolean ocupado = app.isOcupado();
        descobrir.setDisable(ocupado);
        coletar.setDisable(ocupado || app.getFontes().ligadas().isEmpty());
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
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Baixe novas publicações dos municípios que interessam.";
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
        ArrayList<EstadoFonte> lista = new ArrayList<>(app.getFontes().todas());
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
