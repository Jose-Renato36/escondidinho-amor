package diarios.servidor;

import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.coleta.EstadoFonte;
import diarios.coleta.Municipio;
import diarios.coleta.Rodada;
import diarios.extratores.Extrator;
import java.util.ArrayList;
import java.util.List;

/** Escolher municipios, baixar publicacoes novas e ver o que aconteceu em cada busca. */
class PaginaBuscar implements Pagina {

    private final Contexto contexto;

    PaginaBuscar(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/buscar";
    }

    @Override
    public String titulo() {
        return "Buscar diários";
    }

    @Override
    public String descricao() {
        return "Baixe novas publicações dos municípios que interessam.";
    }

    @Override
    public String icone() {
        return "M7 1 H9 V8 L11.5 5.5 L13 7 L8 12 L3 7 L4.5 5.5 L7 8 Z M2 13 H14 V15 H2 Z";
    }

    @Override
    public boolean usaFiltro() {
        return false;
    }

    @Override
    public String montar(Pedido p) {
        Aplicacao app = contexto.app;
        boolean ocupado = app.isOcupado();
        int marcados = app.getFontes().ligadas().size();
        String volta = p.url(caminho(), "q", p.p("q"));
        StringBuilder h = new StringBuilder("<div class=\"estreito\">");
        aviso(h, p, ocupado);

        h.append("<section class=\"cartao\"><h3>1. Marque os municípios · 2. Escolha o período · 3. Busque</h3>")
         .append("<p class=\"sub\">Os textos vêm do Querido Diário, um projeto aberto. É preciso ter internet.</p>")
         .append("<form class=\"acoes\" method=\"post\" action=\"/coletar\">").append(Html.escondido("volta", volta))
         .append("<label>Buscar os últimos <input type=\"number\" name=\"dias\" min=\"1\" max=\"")
         .append(Aplicacao.DIAS_MAXIMO).append("\" value=\"7\"> dias</label><button class=\"botao principal\"")
         .append(ocupado || marcados == 0 ? " disabled" : "").append(">Buscar diários agora</button>")
         .append("<label class=\"marcar\" title=\"Normalmente o programa pula o período que já baixou.\">")
         .append("<input type=\"checkbox\" name=\"refazer\" value=\"sim\"> Baixar de novo o que já tenho</label></form></section>");

        h.append("<p><strong>").append(marcados == 0 ? "Nenhum município marcado: marque ao menos um para buscar."
                : Rotulos.plural(marcados, "município marcado", "municípios marcados")).append("</strong></p>");
        h.append(Html.busca(caminho(), p.escondidos(), p.p("q").isEmpty() ? p.uf : p.p("q"), "Buscar município ou UF", ""));
        h.append("<div class=\"acoes\">");
        formulario(h, "/fontes", "ligar", "sim", volta, "Marcar todos", ocupado);
        formulario(h, "/fontes", "ligar", "nao", volta, "Desmarcar todos", ocupado);
        formulario(h, "/descobrir", "x", "x", volta, "Procurar mais municípios", ocupado);
        formulario(h, "/processar", "x", "x", volta, "Reler a pasta", ocupado);
        h.append("</div>");
        tabela(h, p, volta, ocupado);

        h.append("<details class=\"cartao\"><summary>Buscas anteriores</summary><ul class=\"simples\">");
        for (Rodada r : app.rodadasRecentes()) {
            h.append("<li>").append(Html.esc(Rotulos.dataHora(r.getInicio()))).append("  ·  ")
             .append(r.getTipo().equals("descoberta") ? "procura de municípios"
                     : "busca de " + Rotulos.data(r.getDesde()) + " a " + Rotulos.data(r.getAte()) + ": "
                     + r.baixados() + " baixados, " + r.falhas() + " falhas");
            if (r.getObservacao() != null && !r.getObservacao().isEmpty()) {
                h.append("  ·  ").append(Html.esc(r.getObservacao()));
            }
            h.append("</li>");
        }
        if (app.rodadasRecentes().isEmpty()) {
            h.append("<li class=\"sub\">Nenhuma busca feita ainda.</li>");
        }
        return h.append("</ul></details></div>").toString();
    }

    /** O que esta acontecendo agora, ou o resultado da ultima busca pedida nesta sessao. */
    private void aviso(StringBuilder h, Pedido p, boolean ocupado) {
        if (ocupado) {
            h.append("<div class=\"cartao faixa-aviso\"><span class=\"girando\"></span> Buscando. ")
             .append("A página se atualiza sozinha.</div>");
            return;
        }
        Rodada r = contexto.app.getUltimaRodada();
        if (p.p("aviso").equals("ocupado")) {
            h.append("<div class=\"cartao faixa-aviso\">Já existe uma busca em andamento.</div>");
        } else if (r != null) {
            String frase = r.getTipo().equals("descoberta") ? r.getObservacao()
                    : Rotulos.plural(r.baixados(), "diário novo", "diários novos")
                    + (r.falhas() > 0 ? ", " + Rotulos.plural(r.falhas(), "falha", "falhas") + " (veja a coluna Observação)"
                    : r.baixados() == 0 ? ". Pode não ter havido edição no período: tente mais dias" : "");
            h.append("<div class=\"cartao borda-ok\">Última busca: ").append(Html.esc(frase)).append(".</div>");
        }
    }

    private static void formulario(StringBuilder h, String destino, String campo, String valor, String volta,
                                   String rotulo, boolean desabilitado) {
        h.append("<form method=\"post\" action=\"").append(destino).append("\">").append(Html.escondido(campo, valor))
         .append(Html.escondido("volta", volta)).append("<button class=\"botao\"")
         .append(desabilitado ? " disabled" : "").append('>').append(rotulo).append("</button></form>");
    }

    private void tabela(StringBuilder h, Pedido p, String volta, boolean ocupado) {
        String palavra = Extrator.semAcento((p.p("q").isEmpty() ? p.uf : p.p("q")).toLowerCase());
        List<EstadoFonte> lista = new ArrayList<>();
        for (EstadoFonte f : contexto.app.getFontes().todas()) {
            Municipio m = f.getMunicipio();
            if (palavra.isEmpty() || Extrator.semAcento(m.getNome().toLowerCase()).contains(palavra)
                    || m.getUf().toLowerCase().equals(palavra)) {
                lista.add(f);
            }
        }
        // os marcados e os que ja tem diario primeiro: e o que a pessoa procura
        lista.sort((a, b) -> {
            int marcados = Boolean.compare(b.isLigada(), a.isLigada());
            return marcados != 0 ? marcados : Integer.compare(b.getDiariosNoAcervo(), a.getDiariosNoAcervo());
        });
        if (lista.isEmpty()) {
            h.append(Html.vazio("Nenhum município com esse nome", "Use \"Procurar mais municípios\" para ampliar a lista.",
                    Html.botao("Ver todos", caminho(), false)));
            return;
        }
        h.append("<table><thead><tr><th>Acompanhar</th><th>Município</th><th>Situação</th><th>Última busca</th>")
         .append("<th>Guardados</th><th>Observação</th></tr></thead><tbody>");
        for (EstadoFonte f : lista) {
            Municipio m = f.getMunicipio();
            h.append("<tr><td><form method=\"post\" action=\"/fonte\">")
             .append(Html.escondido("codigo", m.getCodigo())).append(Html.escondido("volta", volta))
             .append("<button class=\"caixa").append(f.isLigada() ? " marcada" : "")
             .append("\" aria-pressed=\"").append(f.isLigada()).append("\" aria-label=\"Acompanhar ")
             .append(Html.esc(m.getNome())).append('"').append(ocupado ? " disabled" : "").append('>')
             .append(f.isLigada() ? "✓" : "").append("</button></form></td><td>")
             .append(Html.esc(m.getNome() + " (" + m.getUf() + ")")).append("</td><td>")
             .append(Html.esc(Rotulos.statusDaFonte(f.getStatus()))).append("</td><td>")
             .append(f.getUltimaTentativa().equals("-") ? "nunca" : Html.esc(Rotulos.dataHora(f.getUltimaTentativa())))
             .append("</td><td>").append(f.getDiariosNoAcervo()).append("</td><td class=\"sub\">")
             .append(Html.esc(Rotulos.motivoDaFalha(f.getMotivo()))).append("</td></tr>");
        }
        h.append("</tbody></table>");
    }
}
