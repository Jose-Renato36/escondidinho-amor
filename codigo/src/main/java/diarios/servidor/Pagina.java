package diarios.servidor;

/** Contrato de toda pagina do painel: onde mora, como se chama e o que mostra. */
interface Pagina {

    String caminho();

    String titulo();

    /** Uma frase no topo dizendo o que a pessoa faz ali. */
    String descricao();

    /** Desenho do icone no menu (caminho SVG de 16x16). */
    String icone();

    /** O corpo da pagina, ja em HTML. */
    String montar(Pedido pedido);

    /** A barra de estado e periodo aparece nesta pagina? */
    default boolean usaFiltro() {
        return true;
    }
}
