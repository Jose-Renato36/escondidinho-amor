package diarios.desktop;

import atlantafx.base.theme.Styles;
import diarios.modelo.Decisao;
import diarios.analise.Rotulos;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Pequenos componentes visuais repetidos nas telas. As cores ficam no estilo.css. */
public final class Estilo {

    private static final String CSS = Estilo.class.getResource("estilo.css").toExternalForm();

    private Estilo() {
    }

    /** Caminho do arquivo estilo.css, para a cena carregar. */
    public static String css() {
        return CSS;
    }

    /** Etiqueta arredondada: tipo e "ok", "aviso", "ruim" ou "neutro". */
    public static Label chip(String texto, String tipo) {
        Label l = new Label(texto);
        l.getStyleClass().addAll("chip", "chip-" + tipo);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    /** A situacao da leitura, sempre com palavra (nao so cor) e explicacao ao passar o mouse. */
    public static Label chipDaSituacao(Decisao d) {
        Label l = chip(Rotulos.situacao(d), switch (d) {
            case ACEITO -> "ok";
            case DUVIDOSO -> "aviso";
            case REJEITADO -> "ruim";
        });
        dica(l, Rotulos.explicacao(d));
        return l;
    }

    public static void dica(javafx.scene.Node no, String texto) {
        Tooltip t = new Tooltip(texto);
        t.setShowDelay(Duration.millis(250));
        t.setWrapText(true);
        t.setMaxWidth(320);
        Tooltip.install(no, t);
    }

    public static Label titulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("cartao-titulo");
        l.setWrapText(true);
        return l;
    }

    public static Label texto(String texto) {
        Label l = new Label(texto);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    public static Label discreto(String texto) {
        Label l = texto(texto);
        l.getStyleClass().add("sub");
        return l;
    }

    public static VBox cartao(Node... filhos) {
        VBox caixa = new VBox(8, filhos);
        caixa.getStyleClass().add("cartao");
        return caixa;
    }

    /** O que mostrar quando nao ha nada: diz por que e o que fazer. Nunca uma area em branco. */
    public static VBox vazio(String titulo, String explicacao, Button acao) {
        Label t = titulo(titulo);
        Label e = discreto(explicacao);
        e.setMaxWidth(360);
        e.setAlignment(Pos.CENTER);
        e.setStyle("-fx-text-alignment: center;");
        VBox caixa = new VBox(8, t, e);
        if (acao != null) {
            caixa.getChildren().add(acao);
        }
        caixa.setAlignment(Pos.CENTER);
        caixa.setPadding(new Insets(24));
        return caixa;
    }

    /** Roda a busca um instante depois de a pessoa parar de digitar, e nao a cada letra. */
    public static void aoDigitar(TextField campo, Runnable acao) {
        PauseTransition espera = new PauseTransition(Duration.millis(220));
        espera.setOnFinished(e -> acao.run());
        campo.textProperty().addListener((o, antes, agora) -> espera.playFromStart());
    }

    public static Button botao(String texto, Runnable aoClicar) {
        Button b = new Button(texto);
        b.getStyleClass().add(Styles.BUTTON_OUTLINED);
        b.setOnAction(e -> aoClicar.run());
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    /**
     * Uma barra horizontal com nome e valor escritos: da para ler o numero sem estimar no eixo.
     * @param parte fracao do maior valor, de 0 a 1
     */
    public static Button barra(String nome, String valor, double parte, String detalhe, Runnable aoClicar) {
        Label n = new Label(nome);
        n.setMinWidth(150);
        n.setPrefWidth(260);
        n.setMaxWidth(260);

        Region cheia = new Region();
        cheia.getStyleClass().add("barra-cheia");
        StackPane trilho = new StackPane(cheia);
        trilho.setAlignment(Pos.CENTER_LEFT);
        trilho.setMinWidth(60);
        cheia.maxWidthProperty().bind(trilho.widthProperty().multiply(Math.max(0.006, Math.min(1, parte))));
        cheia.setPrefHeight(14);
        cheia.setMaxHeight(14);
        HBox.setHgrow(trilho, Priority.ALWAYS);

        Label v = new Label(valor);
        v.getStyleClass().add("ficha-valor");
        v.setMinWidth(130);
        v.setAlignment(Pos.CENTER_RIGHT);

        HBox linha = new HBox(12, n, trilho, v);
        linha.setAlignment(Pos.CENTER_LEFT);
        Button b = new Button();
        b.setGraphic(linha);
        b.getStyleClass().add("linha-barra");
        b.setMaxWidth(Double.MAX_VALUE);
        linha.prefWidthProperty().bind(b.widthProperty().subtract(20));
        b.setAccessibleText(nome + ": " + valor);
        dica(b, nome + "\n" + detalhe);
        if (aoClicar != null) {
            b.setOnAction(e -> aoClicar.run());
        }
        return b;
    }
}
