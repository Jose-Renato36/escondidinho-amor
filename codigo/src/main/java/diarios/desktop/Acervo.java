package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.analise.Visao;
import diarios.empresas.Empresa;
import diarios.empresas.ServicoEmpresas;
import diarios.modelo.Ato;
import diarios.modelo.Diario;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O que as telas consultam: o recorte escolhido no filtro, os atos por identidade e as fichas
 * das empresas. Guarda o que ja procurou, para as tabelas nao irem ao banco a cada linha.
 */
public final class Acervo {

    private final Aplicacao app;
    private final ServicoEmpresas empresas;
    private final Map<String, Optional<Empresa>> fichas = new HashMap<>();
    private final Map<String, Ato> atos = new HashMap<>();
    private final Map<Ato, Diario> donos = new HashMap<>();

    private String uf = null;
    private String municipio = null;
    private Periodo periodo = Periodo.tudo();
    private Visao visao;

    public Acervo(Aplicacao app, ServicoEmpresas empresas) {
        this.app = app;
        this.empresas = empresas;
        recalcular();
    }

    /** O recorte atual: e dele que as telas tiram numeros, listas e graficos. */
    public Visao visao() {
        return visao;
    }

    public String uf()          { return uf; }
    public String municipio()   { return municipio; }
    public Periodo periodo()    { return periodo; }

    public boolean temFiltro() {
        return uf != null || municipio != null || !periodo.equals(Periodo.tudo());
    }

    public void filtrar(String uf, String municipio, Periodo periodo) {
        this.uf = uf;
        this.municipio = municipio;
        this.periodo = periodo;
        recalcular();
    }

    /** Chamado quando os diarios mudam. */
    public void recarregar() {
        atos.clear();
        donos.clear();
        for (Diario d : app.getDiarios()) {
            for (Ato a : d.getAtos()) {
                atos.put(a.getIdentidade(), a);
                donos.put(a, d);
            }
        }
        recalcular();
    }

    private void recalcular() {
        visao = new Visao(app.getDiarios(), app.getPainel(), app.getGrafo(), uf, municipio, periodo);
    }

    public List<String> municipiosDaVisao() {
        List<String> lista = new ArrayList<>();
        for (Diario d : visao.getDiarios()) {
            if (!lista.contains(d.getMunicipio())) {
                lista.add(d.getMunicipio());
            }
        }
        return lista;
    }

    public Ato ato(String identidade) {
        return atos.get(identidade);
    }

    public Diario diarioDe(Ato ato) {
        return donos.get(ato);
    }

    /** A ficha ja guardada no banco, ou null. Nunca usa a rede. */
    public Empresa ficha(String cnpj) {
        Optional<Empresa> guardada = fichas.get(cnpj);
        if (guardada == null) {
            try {
                guardada = empresas.doCache(cnpj);
            } catch (SQLException e) {
                return null;
            }
            fichas.put(cnpj, guardada);
        }
        return guardada.orElse(null);
    }

    /** Depois de uma consulta na Receita: a ficha pode ter acabado de chegar ao banco. */
    public void esquecerFichas() {
        fichas.clear();
    }

    /** A razao social da Receita quando ja foi consultada; senao o nome lido no diario. */
    public String nomeDaEmpresa(String cnpj, String nomeLido) {
        Empresa e = ficha(cnpj);
        if (e != null && !e.getRazaoSocial().isEmpty()) {
            return e.getRazaoSocial();
        }
        return Rotulos.empresa(nomeLido);
    }
}
