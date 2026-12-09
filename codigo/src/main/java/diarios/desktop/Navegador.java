package diarios.desktop;

import diarios.modelo.Contrato;

public interface Navegador {

    void abrirContratos(Contrato selecionado);

    void abrirEmpresas(String cnpj);

    void abrirAtos(String identidade);

    void abrirColeta(String uf);

    void filtrarEstado(String uf);

    void limparFiltros();
}
