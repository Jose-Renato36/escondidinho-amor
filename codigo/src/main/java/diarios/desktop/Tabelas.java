package diarios.desktop;

import atlantafx.base.theme.Styles;
import diarios.modelo.Contrato;
import java.util.function.Function;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import java.util.function.Consumer;

/** Montagem de tabelas e colunas, para as abas nao repetirem o mesmo codigo. */
final class Tabelas {

    private Tabelas() {
    }

    /** Ajustes comuns: colunas ocupam a largura toda e a tabela vazia explica o motivo. */
    static <T> void preparar(TableView<T> tabela, Node quandoVazia) {
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabela.getStyleClass().add(Styles.STRIPED);
        tabela.setPlaceholder(quandoVazia);
    }

    /** Coluna de texto: o leitor diz como tirar o texto de cada linha da tabela. */
    static <T> TableColumn<T, String> texto(String nome, double largura, Function<T, String> leitor) {
        TableColumn<T, String> coluna = new TableColumn<>(nome);
        coluna.setPrefWidth(largura);
        coluna.setCellValueFactory(v -> new SimpleStringProperty(leitor.apply(v.getValue())));
        return coluna;
    }

    /** Coluna em duas linhas (nome em cima, detalhe embaixo); ordena pela primeira. */
    static <T> TableColumn<T, String> duasLinhas(String nome, double largura,
                                                 Function<T, String> principal, Function<T, String> detalhe) {
        TableColumn<T, String> coluna = texto(nome, largura, principal);
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                T linha = vazio || getTableRow() == null ? null : getTableRow().getItem();
                if (linha == null) {
                    setGraphic(null);
                    return;
                }
                Label cima = new Label(item);
                cima.getStyleClass().add("ficha-valor");
                Label baixo = new Label(detalhe.apply(linha));
                baixo.getStyleClass().addAll("sub", Styles.TEXT_SMALL);
                setGraphic(new VBox(1, cima, baixo));
            }
        });
        return coluna;
    }

    /** Coluna numerica: ordena pelo numero, mostra em reais e alinha a direita. */
    static <T> TableColumn<T, Double> reais(String nome, double largura, Function<T, Double> leitor) {
        TableColumn<T, Double> coluna = new TableColumn<>(nome);
        coluna.setPrefWidth(largura);
        coluna.setMinWidth(largura);
        coluna.setCellValueFactory(v -> new SimpleObjectProperty<>(leitor.apply(v.getValue())));
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Double item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : Contrato.formatarReal(item));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
        return coluna;
    }

    /** Coluna de data: mostra dd/mm/aaaa mas ordena como aaaa-mm-dd. */
    static <T> TableColumn<T, String> data(String nome, Function<T, String> leitorIso) {
        TableColumn<T, String> coluna = texto(nome, 100, leitorIso);
        coluna.setMinWidth(100);
        coluna.setMaxWidth(120);
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio ? null : diarios.analise.Rotulos.data(item));
            }
        });
        return coluna;
    }

    /** Dois cliques (ou Enter) numa linha abrem o detalhe em outra tela. */
    static <T> void aoAbrir(TableView<T> tabela, Consumer<T> acao) {
        tabela.setRowFactory(t -> {
            TableRow<T> linha = new TableRow<>();
            linha.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !linha.isEmpty()) {
                    acao.accept(linha.getItem());
                }
            });
            return linha;
        });
        tabela.setOnKeyPressed(e -> {
            T item = tabela.getSelectionModel().getSelectedItem();
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && item != null) {
                acao.accept(item);
            }
        });
    }
}
