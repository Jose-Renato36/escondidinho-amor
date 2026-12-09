package diarios.servidor;

import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.List;

/** O que envolve toda pagina: menu, titulo, barra de filtros e o aviso de trabalho em andamento. */
class Moldura {

    private static final int SEGUNDOS_ENTRE_ATUALIZACOES = 3;

    private final Contexto contexto;
    private final List<Pagina> paginas;

    Moldura(Contexto contexto, List<Pagina> paginas) {
        this.contexto = contexto;
        this.paginas = paginas;
    }

    /** @param atual a pagina marcada no menu, ou null para paginas fora dele */
    String montar(Pagina atual, Pedido pedido, String titulo, String descricao, String corpo) {
        StringBuilder h = new StringBuilder();
        boolean trabalhando = contexto.app.isOcupado() || !contexto.getConsultando().isEmpty();
        h.append("<!DOCTYPE html><html lang=\"pt-BR\"><head><meta charset=\"UTF-8\">")
         .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">");
        if (trabalhando) {
            h.append("<meta http-equiv=\"refresh\" content=\"").append(SEGUNDOS_ENTRE_ATUALIZACOES).append("\">");
        }
        h.append("<title>").append(Html.esc(titulo)).append(" · Diários Oficiais</title>")
         .append("<link rel=\"stylesheet\" href=\"/estilo.css\"><script src=\"/app.js\"></script></head><body>")
         .append("<a class=\"pular\" href=\"#conteudo\">Pular para o conteúdo</a><div class=\"janela\">");
        menu(h, atual, pedido);
        h.append("<main><header class=\"cabecalho\"><div><h1>").append(Html.esc(titulo))
         .append("</h1><p class=\"sub\">").append(Html.esc(descricao)).append("</p></div>")
         .append("<span class=\"sub pequeno\">");
        if (trabalhando) {
            String o = contexto.app.isOcupado() ? contexto.app.getProgresso() : contexto.getConsultando();
            h.append("<span class=\"girando\"></span> ").append(Html.esc(o.isEmpty() ? "trabalhando" : o)).append("…");
        } else {
            h.append("Atualizado em ").append(Html.esc(Rotulos.dataHora(contexto.app.getUltimoProcessamento())));
        }
        h.append("</span></header>");
        if (atual != null && atual.usaFiltro()) {
            filtros(h, atual.caminho(), pedido);
        }
        h.append("<div class=\"conteudo\" id=\"conteudo\">").append(corpo).append("</div></main></div></body></html>");
        return h.toString();
    }

    private void menu(StringBuilder h, Pagina atual, Pedido pedido) {
        h.append("<nav class=\"lateral\" aria-label=\"Principal\"><div class=\"marca\">Diários Oficiais")
         .append("<span class=\"sub pequeno\">gastos e normas das cidades</span></div><ul>");
        for (Pagina p : paginas) {
            h.append("<li><a href=\"").append(Html.esc(pedido.url(p.caminho()))).append('"');
            if (p == atual) {
                h.append(" class=\"ativo\" aria-current=\"page\"");
            }
            h.append(" title=\"").append(Html.esc(p.descricao())).append("\">")
             .append("<svg viewBox=\"0 0 16 16\" aria-hidden=\"true\"><path fill-rule=\"evenodd\" d=\"")
             .append(p.icone()).append("\"/></svg><span>").append(Html.esc(p.titulo())).append("</span></a></li>");
        }
        h.append("</ul><button type=\"button\" class=\"botao\" data-tema>Modo claro / escuro</button></nav>");
    }

    private void filtros(StringBuilder h, String caminho, Pedido p) {
        h.append("<div class=\"filtros\"><form method=\"get\" action=\"").append(caminho).append("\">")
         .append(Html.escondido("tipo", Pedido.nome(p.tipo)))
         .append("<label>Estado <select name=\"uf\" data-envia>").append(Html.opcao("", "Todos os estados", p.uf));
        List<String> comDiario = new ArrayList<>();
        List<String> ufs = new ArrayList<>();
        for (Diario d : contexto.app.getDiarios()) {
            ufs.add(Rotulos.uf(d.getMunicipio()));
        }
        for (String sigla : Rotulos.siglas()) {
            int n = java.util.Collections.frequency(ufs, sigla);
            if (n > 0) {
                comDiario.add(sigla);
                h.append(Html.opcao(sigla, Rotulos.estado(sigla) + " (" + sigla + ") · " + n, p.uf));
            }
        }
        for (String sigla : Rotulos.siglas()) {
            if (!comDiario.contains(sigla)) {
                h.append(Html.opcao(sigla, Rotulos.estado(sigla) + " (" + sigla + ") · sem diários", p.uf));
            }
        }
        h.append("</select></label><label>Município <select name=\"mun\" data-envia")
         .append(p.municipios.isEmpty() ? " disabled" : "").append('>')
         .append(Html.opcao("", "Todos os municípios", p.municipio));
        for (String m : p.municipios) {
            h.append(Html.opcao(m, Rotulos.municipio(m), p.municipio));
        }
        h.append("</select></label>");

        h.append("<span class=\"rotulado\">Período <span class=\"segmentos\">");
        Periodo.Tipo[] tipos = {Periodo.Tipo.TUDO, Periodo.Tipo.DIA, Periodo.Tipo.SEMANA, Periodo.Tipo.MES};
        String[] nomes = {"Tudo", "Dia", "Semana", "Mês"};
        for (int i = 0; i < tipos.length; i++) {
            h.append("<a href=\"")
             .append(Html.esc(p.urlComFiltro(caminho, p.uf, p.municipio, Pedido.nome(tipos[i]), "")))
             .append(p.tipo == tipos[i] ? "\" class=\"ativo\" aria-current=\"true\">" : "\">")
             .append(nomes[i]).append("</a>");
        }
        h.append("</span></span>");

        if (p.tipo != Periodo.Tipo.TUDO) {
            int i = p.periodos.indexOf(p.periodo);
            h.append("<span class=\"rotulado\">");
            seta(h, caminho, p, i + 1, "‹", "Período anterior com diários");
            h.append("<select name=\"p\" data-envia aria-label=\"Qual período\">");
            for (Periodo q : p.periodos) {
                h.append(Html.opcao(q.getDe(), q.getRotulo(), p.periodo.getDe()));
            }
            h.append("</select>");
            seta(h, caminho, p, i - 1, "›", "Período seguinte com diários");
            h.append("</span>");
        }
        if (p.temFiltro()) {
            h.append(Html.botao("Limpar", caminho, false));
        }
        h.append("<noscript><button class=\"botao\">Aplicar</button></noscript></form></div>");
    }

    private static void seta(StringBuilder h, String caminho, Pedido p, int destino, String sinal, String dica) {
        if (destino < 0 || destino >= p.periodos.size()) {
            h.append("<span class=\"botao apagado\" aria-hidden=\"true\">").append(sinal).append("</span>");
            return;
        }
        h.append("<a class=\"botao\" title=\"").append(dica).append("\" aria-label=\"").append(dica)
         .append("\" href=\"").append(Html.esc(p.urlComFiltro(caminho, p.uf, p.municipio,
                 Pedido.nome(p.tipo), p.periodos.get(destino).getDe())))
         .append("\">").append(sinal).append("</a>");
    }
}
