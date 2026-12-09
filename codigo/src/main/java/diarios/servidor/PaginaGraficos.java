package diarios.servidor;

import diarios.analise.Rotulos;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Graficos alimentados por consultas SQL no banco (WHERE e GROUP BY), nao por lacos em Java. */
class PaginaGraficos implements Pagina {

    private static final int EMPRESAS_NO_GRAFICO = 8;

    private final Contexto contexto;

    PaginaGraficos(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/graficos";
    }

    @Override
    public String titulo() {
        return "Gráficos";
    }

    @Override
    public String descricao() {
        return "Compare valores num relance. Passe o mouse numa barra para ver mais.";
    }

    @Override
    public String icone() {
        return "M1 15 V8 H4 V15 Z M6.5 15 V1 H9.5 V15 Z M12 15 V5 H15 V15 Z";
    }

    @Override
    public String montar(Pedido p) {
        List<String> onde = new ArrayList<>();
        for (Diario d : p.visao.getDiarios()) {
            if (!onde.contains(d.getMunicipio())) {
                onde.add(d.getMunicipio());
            }
        }
        String de = p.periodo.getDe();
        String ate = p.periodo.getAte();
        try {
            List<Object[]> municipios = contexto.banco.valorPorMunicipio(onde, de, ate);
            if (municipios.isEmpty()) {
                return Html.vazio("Sem contratações para comparar", "Mude o filtro no alto ou busque mais diários.",
                        Html.botao("Buscar diários", p.url("/buscar"), true));
            }
            StringBuilder h = new StringBuilder("<div class=\"estreito\">");
            porMunicipio(h, p, municipios);
            porEmpresa(h, p, contexto.banco.maioresFornecedores(EMPRESAS_NO_GRAFICO, onde, de, ate));
            qualidade(h, contexto.banco.atosPorDecisao(onde, de, ate));
            return h.append("</div>").toString();
        } catch (SQLException e) {
            return Html.vazio("Não consegui montar os gráficos", "Feche o programa, abra de novo e tente outra vez. "
                    + "Detalhe: " + e.getMessage(), "");
        }
    }

    private void porMunicipio(StringBuilder h, Pedido p, List<Object[]> linhas) {
        h.append("<section class=\"cartao\"><h3>Valor contratado por município</h3>")
         .append("<p class=\"sub\">Soma das contratações encontradas.</p>");
        double maior = numero(linhas.get(0)[1]);
        for (Object[] linha : linhas) {
            String m = String.valueOf(linha[0]);
            h.append(Html.barra(Rotulos.municipio(m), Contrato.formatarReal(BigDecimal.valueOf(numero(linha[1]))),
                    numero(linha[1]) / maior,
                    Rotulos.plural((int) numero(linha[2]), "contratação", "contratações"),
                    p.urlComFiltro("/contratos", Rotulos.uf(m).equals("??") ? "" : Rotulos.uf(m), m,
                            Pedido.nome(p.tipo), "")));
        }
        h.append("</section>");
    }

    private void porEmpresa(StringBuilder h, Pedido p, List<Object[]> linhas) {
        h.append("<section class=\"cartao\"><h3>Empresas com maior valor</h3>")
         .append("<p class=\"sub\">Somado por CNPJ. Clique para ver a empresa.</p>");
        double maior = numero(linhas.get(0)[2]);
        for (Object[] linha : linhas) {
            String cnpj = String.valueOf(linha[0]);
            String lido = linha[1] == null ? null : String.valueOf(linha[1]);
            h.append(Html.barra(contexto.nomeDaEmpresa(cnpj, lido), Contrato.formatarReal(BigDecimal.valueOf(numero(linha[2]))),
                    numero(linha[2]) / maior,
                    "CNPJ " + cnpj + " · " + Rotulos.plural((int) numero(linha[3]), "contratação", "contratações"),
                    p.url("/empresas", "cnpj", cnpj)));
        }
        h.append("</section>");
    }

    /** Uma barra dividida: quanto da leitura e confiavel, com a contagem escrita embaixo. */
    private static void qualidade(StringBuilder h, List<Object[]> linhas) {
        double total = 0;
        for (Object[] linha : linhas) {
            total += numero(linha[1]);
        }
        h.append("<section class=\"cartao\"><h3>Quanto da leitura é confiável</h3><p class=\"sub\">Atos marcados ")
         .append("como \"Conferir\" têm poucos dados: leia o original antes de usar.</p><div class=\"faixa\">");
        StringBuilder legenda = new StringBuilder("<div class=\"acoes\">");
        for (Object[] linha : linhas) {
            Decisao d = Decisao.valueOf(String.valueOf(linha[0]));
            double parte = numero(linha[1]) * 100 / total;
            h.append("<span class=\"faixa-").append(d.name().toLowerCase()).append("\" style=\"width:")
             .append(String.format(Locale.ROOT, "%.2f", parte)).append("%\"></span>");
            legenda.append("<span class=\"legenda\">").append(Html.chipDaSituacao(d)).append(" <span class=\"sub\">")
                   .append(Rotulos.plural((int) numero(linha[1]), "ato", "atos")).append(" (")
                   .append(Math.round(parte)).append("%)</span></span>");
        }
        h.append("</div>").append(legenda).append("</div></section>");
    }

    private static double numero(Object valor) {
        return ((Number) valor).doubleValue();
    }
}
