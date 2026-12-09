package diarios.desktop;

import atlantafx.base.theme.Styles;
import diarios.modelo.Contrato;
import java.math.BigDecimal;
import java.util.function.Function;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import java.util.function.Consumer;

public final class Tabelas {

    private Tabelas() {
    }

    public static <T> void ligarTexto(TableColumn<T, String> coluna, Function<T, String> leitor) {
        coluna.setCellValueFactory(v -> new SimpleStringProperty(leitor.apply(v.getValue())));
    }

    public static <T> void ligarDuasLinhas(TableColumn<T, String> coluna,
                                           Function<T, String> principal, Function<T, String> detalhe) {
        ligarTexto(coluna, principal);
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
    }

    public static <T> void ligarReais(TableColumn<T, BigDecimal> coluna, Function<T, BigDecimal> leitor) {
        coluna.setCellValueFactory(v -> new SimpleObjectProperty<>(leitor.apply(v.getValue())));
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : Contrato.formatarReal(item));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
    }

    public static <T> void ligarData(TableColumn<T, String> coluna, Function<T, String> leitorIso) {
        ligarTexto(coluna, leitorIso);
        coluna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio ? null : diarios.analise.Rotulos.data(item));
            }
        });
    }

    public static <T> void aoAbrir(TableView<T> tabela, Consumer<T> acao) {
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
