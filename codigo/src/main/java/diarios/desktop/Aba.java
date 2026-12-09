package diarios.desktop;

import javafx.scene.Node;

public interface Aba {

    String getTitulo();

    String getDescricao();

    Node getConteudo();

    void atualizar();

    default void focarBusca() {
    }
}
