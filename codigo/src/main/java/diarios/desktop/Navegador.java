package diarios.desktop;

import diarios.modelo.Contrato;

/** Os caminhos entre telas: clicar num numero leva ate o que ele conta. */
public interface Navegador {

    /** @param selecionado a contratacao a destacar, ou null para so abrir a lista */
    void abrirContratos(Contrato selecionado);

    /** @param cnpj a empresa a destacar, ou null para so abrir a lista */
    void abrirEmpresas(String cnpj);

    /** @param identidade o ato a abrir, ou null para so abrir a lista */
    void abrirAtos(String identidade);

    /** @param uf estado cujos municipios mostrar, ou null para todos */
    void abrirColeta(String uf);

    void filtrarEstado(String uf);

    void limparFiltros();
}
