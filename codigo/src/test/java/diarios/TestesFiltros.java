package diarios;

import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.analise.Visao;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.persistencia.Banco;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O filtro por estado, municipio e periodo, e a releitura que aproveita o que ja foi lido. */
class TestesFiltros {

    private static Aplicacao app;

    @BeforeAll
    static void processar() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
        app = new Aplicacao();
        app.processarPasta();
    }

    @Test
    @DisplayName("so aparecem dias, semanas e meses que tem diario, do mais novo para o mais antigo")
    void periodosDisponiveis() {
        List<String> datas = List.of("2026-03-11", "2026-03-25", "2026-09-29", "2026-09-29", "0000-00-00");
        ArrayList<Periodo> meses = Periodo.disponiveis(Periodo.Tipo.MES, datas);
        assertEquals("[Setembro de 2026, Março de 2026]", meses.toString());
        ArrayList<Periodo> semanas = Periodo.disponiveis(Periodo.Tipo.SEMANA, datas);
        assertEquals("Semana de 28/09 a 04/10/2026", semanas.get(0).getRotulo());
        assertTrue(semanas.get(0).contem("2026-09-29"));
        assertEquals(3, Periodo.disponiveis(Periodo.Tipo.DIA, datas).size());
    }

    @Test
    @DisplayName("filtrar por estado e periodo recalcula contratos, atos e normas")
    void visaoPorEstadoEPeriodo() {
        Visao tudo = visao(null, Periodo.tudo());
        Visao pernambuco = visao("PE", Periodo.tudo());
        Visao minas = visao("MG", Periodo.tudo());
        assertEquals(tudo.getPainel().getContratos().size(),
                pernambuco.getPainel().getContratos().size() + minas.getPainel().getContratos().size());
        for (Contrato c : pernambuco.getPainel().getContratos()) {
            assertEquals("PE", Rotulos.uf(c.getMunicipio()));
        }
        Periodo marco = Periodo.disponiveis(Periodo.Tipo.MES, List.of("2026-03-25")).get(0);
        assertEquals(0, visao("PE", marco).getDiarios().size());
        assertEquals(minas.getPainel().total(), visao(null, marco).getPainel().total(), 0.001);
        assertEquals(0, visao("SP", Periodo.tudo()).getCobertura().getTotalAtos());
    }

    @Test
    @DisplayName("as consultas SQL com filtro batem com o recorte em memoria")
    void bancoFiltrado() throws SQLException {
        try (Banco banco = Banco.emMemoria()) {
            banco.salvar(app.getDiarios(), app.getPainel(), app.getGrafo());
            ArrayList<Object[]> linhas = banco.valorPorMunicipio(
                    new ArrayList<>(List.of("recife")), "2026-09-01", "2026-09-30");
            assertEquals(1, linhas.size());
            assertEquals(visao("PE", Periodo.tudo()).getPainel().total(),
                    ((Number) linhas.get(0)[1]).doubleValue(), 0.001);
            assertTrue(banco.valorPorMunicipio(new ArrayList<>(), "0000-00-00", "9999-99-99").isEmpty());
        }
    }

    @Test
    @DisplayName("reler a pasta aproveita o diario que nao mudou e o texto bruto continua acessivel")
    void releituraAproveitaOQueJaLeu() {
        Diario antes = app.getDiarios().get(1);
        int atos = app.getCobertura().getTotalAtos();
        app.processarPasta();
        assertSame(antes, app.getDiarios().get(1));
        assertEquals(atos, app.getCobertura().getTotalAtos());
        assertTrue(antes.getTextoBruto().length() > 1000, "texto bruto relido do arquivo");
    }

    private static Visao visao(String uf, Periodo periodo) {
        return new Visao(app.getDiarios(), app.getPainel(), app.getGrafo(), uf, null, periodo);
    }
}
