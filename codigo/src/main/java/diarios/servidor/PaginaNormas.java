package diarios.servidor;

import diarios.analise.Rotulos;
import diarios.extratores.Extrator;
import diarios.modelo.Acao;
import diarios.modelo.Relacao;
import java.util.ArrayList;
import java.util.List;

/** Quem altera, revoga, prorroga ou cita qual norma. Por padrao so o que muda alguma coisa. */
class PaginaNormas implements Pagina {

    private static final int LIMITE = 300;

    @Override
    public String caminho() {
        return "/normas";
    }

    @Override
    public String titulo() {
        return "Leis e decretos";
    }

    @Override
    public String descricao() {
        return "Quais normas foram alteradas, revogadas ou prorrogadas, e por qual publicação.";
    }

    @Override
    public String icone() {
        return "M7 1 H9 V3 H14 V4.5 H9 V13 H12 V15 H4 V13 H7 V4.5 H2 V3 H7 Z M0 10 L3 5 L6 10 Z M10 10 L13 5 L16 10 Z";
    }

    @Override
    public String montar(Pedido p) {
        String mostrar = p.p("mostrar");
        String palavra = Extrator.semAcento(p.p("q").toLowerCase()).replace("nº ", "");
        List<Relacao> lista = new ArrayList<>();
        for (Relacao r : p.visao.getGrafo().getArestas()) {
            boolean citacao = r.getAcao() == Acao.CITA;
            boolean doTipo = mostrar.equals("tudo") || (mostrar.equals("citacoes") == citacao);
            String legivel = Extrator.semAcento((Rotulos.norma(r.getAlvo()) + " " + Rotulos.ato(r.getOrigem()))
                    .toLowerCase()).replace("nº ", "");
            if (doTipo && (palavra.isEmpty() || legivel.contains(palavra))) {
                lista.add(r);
            }
        }
        StringBuilder h = new StringBuilder("<div class=\"estreito\">");
        h.append(Html.busca(caminho(), p.escondidos(), p.p("q"), "Buscar norma, por exemplo: portaria 074",
                "<select name=\"mostrar\" data-envia aria-label=\"O que mostrar\">"
                        + Html.opcao("", "O que muda (altera, revoga, prorroga)", mostrar)
                        + Html.opcao("citacoes", "Só citações", mostrar)
                        + Html.opcao("tudo", "Tudo", mostrar) + "</select>"));
        h.append("<p class=\"sub\">").append(Rotulos.plural(lista.size(), "ligação entre normas", "ligações entre normas"))
         .append(lista.size() > LIMITE ? " (mostrando as primeiras " + LIMITE + "; use a busca)" : "").append("</p>");
        if (lista.isEmpty()) {
            h.append(Html.vazio("Nenhuma norma encontrada", "Escolha \"Tudo\" para ver também as normas apenas citadas.",
                    Html.botao("Ver tudo", p.url(caminho(), "mostrar", "tudo"), false)));
        } else {
            h.append("<table><thead><tr><th>Publicação (clique para ler)</th><th>O que faz</th><th>Norma atingida</th>")
             .append("</tr></thead><tbody>");
            for (Relacao r : lista.subList(0, Math.min(LIMITE, lista.size()))) {
                h.append("<tr><td><a href=\"").append(Html.esc(p.url("/atos", "ato", r.getOrigem()))).append("\">")
                 .append(Html.esc(Rotulos.ato(r.getOrigem()))).append("</a></td><td>").append(Rotulos.acao(r.getAcao()))
                 .append("</td><td>").append(Html.esc(Rotulos.norma(r.getAlvo()))).append("</td></tr>");
            }
            h.append("</tbody></table>");
        }
        return h.append("</div>").toString();
    }
}
