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

/** Liga as colunas declaradas no FXML aos dados, para os controllers nao repetirem o mesmo codigo. */
public final class Tabelas {

    private Tabelas() {
    }

    /** Coluna de texto: o leitor diz como tirar o texto de cada linha da tabela. */
    public static <T> void ligarTexto(TableColumn<T, String> coluna, Function<T, String> leitor) {
        coluna.setCellValueFactory(v -> new SimpleStringProperty(leitor.apply(v.getValue())));
    }

    /** Coluna em duas linhas (nome em cima, detalhe embaixo); ordena pela primeira. */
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

    /** Coluna numerica: ordena pelo numero, mostra em reais e alinha a direita. */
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

    /** Coluna de data: mostra dd/mm/aaaa mas ordena como aaaa-mm-dd. */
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

    /** Dois cliques (ou Enter) numa linha abrem o detalhe em outra tela. */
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
