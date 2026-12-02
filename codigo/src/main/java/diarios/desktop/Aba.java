package diarios.desktop;

import javafx.scene.Node;

/** Contrato de toda tela da janela: titulo, explicacao e conteudo, atualizado quando os dados mudam. */
public interface Aba {

    String getTitulo();

    /** Uma frase no topo da tela dizendo o que a pessoa faz ali. */
    String getDescricao();

    Node getConteudo();

    /** Chamada na thread da interface sempre que o processamento termina. */
    void atualizar();

    /** Atalho Ctrl+F: telas com campo de busca levam o cursor ate ele. */
    default void focarBusca() {
    }
}
