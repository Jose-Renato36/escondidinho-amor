package diarios.servidor;

interface Pagina {

    String caminho();

    String titulo();

    String descricao();

    String icone();

    String montar(Pedido pedido);

    default boolean usaFiltro() {
        return true;
    }
}
