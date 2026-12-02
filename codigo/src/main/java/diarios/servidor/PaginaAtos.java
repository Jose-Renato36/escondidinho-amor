package diarios.servidor;

import diarios.analise.Assunto;
import diarios.analise.Rotulos;
import diarios.etapas.Privacidade;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;

/** Todos os atos, com busca e filtros, e o escolhido: resumo primeiro, texto depois. */
class PaginaAtos implements Pagina {

    private static final int POR_PAGINA = 60;
    private static final int MARGEM_DA_PROVA = 60;

    private static final String[] ASSUNTOS = {
        Assunto.CONTRATACAO, Assunto.LICITACAO, Assunto.PESSOAL, Assunto.NORMA, Assunto.ORCAMENTO,
        Assunto.NOTIFICACAO, Assunto.OUTRO
    };

    private final Contexto contexto;

    PaginaAtos(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/atos";
    }

    @Override
    public String titulo() {
        return "Atos publicados";
    }

    @Override
    public String descricao() {
        return "Cada publicação do diário, com um resumo em frase simples e o texto original.";
    }

    @Override
    public String icone() {
        return "M1 3 H15 V5 H1 Z M1 7 H15 V9 H1 Z M1 11 H10 V13 H1 Z";
    }

    /** Sem diferenca de acento ou maiuscula, e com todas as palavras digitadas, em qualquer ordem. */
    static ArrayList<Ato> listar(Pedido p) {
        String[] palavras = Extrator.semAcento(p.p("q").toLowerCase()).split("\\s+");
        ArrayList<Ato> lista = new ArrayList<>();
        for (Diario d : p.visao.getDiarios()) {
            for (Ato a : d.getAtos()) {
                boolean combina = (p.p("assunto").isEmpty() || p.p("assunto").equals(Assunto.de(a)))
                        && (p.p("situacao").isEmpty() || p.p("situacao").equals(a.getDecisao().name()));
                for (String palavra : palavras) {
                    combina = combina && (palavra.isEmpty() || a.getTextoDeBusca().contains(palavra));
                }
                if (combina) {
                    lista.add(a);
                }
            }
        }
        return lista;
    }

    @Override
    public String montar(Pedido p) {
        ArrayList<Ato> lista = listar(p);
        Ato escolhido = p.p("ato").isEmpty() ? null : contexto.ato(p.p("ato"));
        int paginas = Math.max(1, (lista.size() + POR_PAGINA - 1) / POR_PAGINA);
        int pagina = Math.max(1, Math.min(paginas, Formulario.inteiro("n=" + p.p("n"), "n", 0)));
        if (p.p("n").isEmpty() && escolhido != null && lista.contains(escolhido)) {
            pagina = lista.indexOf(escolhido) / POR_PAGINA + 1; // abre a pagina onde ele esta
        }
        if (escolhido == null && !lista.isEmpty()) {
            escolhido = lista.get((pagina - 1) * POR_PAGINA);
        }

        StringBuilder h = new StringBuilder("<div class=\"mestre\"><section class=\"lista\">");
        StringBuilder selecoes = new StringBuilder("<select name=\"assunto\" data-envia aria-label=\"Assunto\">")
                .append(Html.opcao("", "Todos os assuntos", p.p("assunto")));
        for (String a : ASSUNTOS) {
            selecoes.append(Html.opcao(a, Rotulos.assunto(a), p.p("assunto")));
        }
        selecoes.append("</select><select name=\"situacao\" data-envia aria-label=\"Situação\">")
                .append(Html.opcao("", "Qualquer situação", p.p("situacao")));
        for (Decisao d : Decisao.values()) {
            selecoes.append(Html.opcao(d.name(), Rotulos.situacao(d), p.p("situacao")));
        }
        selecoes.append("</select>");
        h.append(Html.busca(caminho(), p.escondidos(), p.p("q"), "Buscar palavras no título ou no texto",
                selecoes.toString()));
        h.append("<p class=\"sub\">").append(Rotulos.plural(lista.size(), "ato encontrado", "atos encontrados"))
         .append("</p>");
        if (lista.isEmpty()) {
            h.append(Html.vazio("Nenhum ato encontrado", "Tente outra palavra ou limpe os filtros.",
                    Html.botao("Limpar filtros", p.url(caminho()), false)));
        } else {
            tabela(h, p, lista, escolhido, pagina);
            if (paginas > 1) {
                h.append("<div class=\"linha entre\">")
                 .append(pagina > 1 ? Html.botao("‹ Anteriores", endereco(p, pagina - 1, ""), false) : "<span></span>")
                 .append("<span class=\"sub\">página ").append(pagina).append(" de ").append(paginas).append("</span>")
                 .append(pagina < paginas ? Html.botao("Próximos ›", endereco(p, pagina + 1, ""), false) : "<span></span>")
                 .append("</div>");
            }
        }
        h.append("</section><aside class=\"detalhe\" id=\"detalhe\">");
        if (escolhido == null) {
            h.append(Html.vazio("Escolha uma publicação", "O resumo, os dados e o texto aparecem aqui.", ""));
        } else {
            detalhe(h, escolhido);
        }
        return h.append("</aside></div>").toString();
    }

    private String endereco(Pedido p, int pagina, String ato) {
        return p.url(caminho(), "q", p.p("q"), "assunto", p.p("assunto"), "situacao", p.p("situacao"),
                "n", String.valueOf(pagina), "ato", ato);
    }

    private void tabela(StringBuilder h, Pedido p, ArrayList<Ato> lista, Ato escolhido, int pagina) {
        h.append("<table><thead><tr><th>Publicação</th><th class=\"extra\">Assunto</th><th>Situação</th></tr></thead><tbody>");
        for (int i = (pagina - 1) * POR_PAGINA; i < Math.min(lista.size(), pagina * POR_PAGINA); i++) {
            Ato a = lista.get(i);
            h.append(a == escolhido ? "<tr class=\"escolhido\">" : "<tr>").append("<td><a href=\"")
             .append(Html.esc(endereco(p, pagina, a.getIdentidade()) + "#detalhe")).append("\"><strong>")
             .append(Html.esc(Privacidade.mascararCpf(a.getTitulo()))).append("</strong></a><span class=\"sub pequeno\">")
             .append(Html.esc(Rotulos.municipio(a.getMunicipio()))).append(" · ")
             .append(Rotulos.data(a.getDataDiario())).append("</span></td><td class=\"extra numero-celula\">")
             .append(Html.esc(Rotulos.assunto(Assunto.de(a)))).append("</td><td>")
             .append(Html.chipDaSituacao(a.getDecisao())).append("</td></tr>");
        }
        h.append("</tbody></table>");
    }

    private void detalhe(StringBuilder h, Ato a) {
        Diario dono = contexto.diarioDe(a);
        h.append("<h2>").append(Html.esc(Privacidade.mascararCpf(a.getTitulo()))).append("</h2><div class=\"acoes\">")
         .append(Html.chipDaSituacao(a.getDecisao()))
         .append(Html.chip(Rotulos.tipoDeAto(a.getEspecie()), "neutro"))
         .append(Html.chip(Rotulos.assunto(Assunto.de(a)), "neutro")).append("</div>");
        h.append("<div class=\"cartao\"><h3>Em resumo</h3><p>")
         .append(Html.esc(contexto.app.leitor().ler(a, a.getDataDiario()))).append("</p></div>");
        h.append("<div class=\"cartao\"><h3>Texto original</h3><p class=\"sub\">Os dados encontrados aparecem ")
         .append("marcados.</p><pre class=\"texto\">").append(marcado(a)).append("</pre></div>");
        h.append("<div class=\"cartao\"><h3>Dados encontrados</h3>");
        if (a.getFatos().isEmpty()) {
            h.append("<p class=\"sub\">Nenhum dado encontrado neste ato.</p>");
        }
        for (TipoFato tipo : TipoFato.values()) {
            ArrayList<Fato> fatos = a.getFatosDoTipo(tipo);
            if (fatos.isEmpty()) {
                continue;
            }
            h.append(tipo == TipoFato.VALOR || tipo == TipoFato.CNPJ ? "<details open>" : "<details>")
             .append("<summary>").append(Rotulos.tipoDeFato(tipo)).append(" (").append(fatos.size()).append(")</summary>");
            for (Fato f : fatos) {
                String valor = tipo == TipoFato.REFERENCIA ? Rotulos.norma(f.getValor()) : f.getValor();
                h.append("<p><strong>").append(Html.esc(valor)).append("</strong>");
                if (dono != null) {
                    h.append("<br><span class=\"sub\">…")
                     .append(Html.esc(Privacidade.mascararCpf(f.provar(dono.getTextoLimpo(), MARGEM_DA_PROVA))))
                     .append("…</span>");
                }
                h.append("</p>");
            }
            h.append("</details>");
        }
        h.append("</div><div class=\"cartao\"><h3>Por que \"").append(Rotulos.situacao(a.getDecisao()))
         .append("\"?</h3><p>").append(Html.esc(Rotulos.explicacao(a.getDecisao())))
         .append("</p><p class=\"sub\">Neste ato: ").append(Html.esc(a.getMotivo())).append(".</p></div>");
    }

    /** O texto do ato com os fatos marcados e os CPFs mascarados (mascarar nao muda o tamanho). */
    static String marcado(Ato a) {
        String texto = Privacidade.mascararCpf(a.getTexto());
        ArrayList<int[]> trechos = new ArrayList<>();
        for (Fato f : a.getFatos()) {
            trechos.add(new int[] {f.getInicio() - a.getPosicao(), f.getFim() - a.getPosicao()});
        }
        trechos.sort((x, y) -> Integer.compare(x[0], y[0]));
        StringBuilder s = new StringBuilder();
        int cursor = 0;
        for (int[] t : trechos) {
            if (t[0] < cursor || t[1] > texto.length()) {
                continue; // sobreposto a um ja marcado
            }
            s.append(Html.esc(texto.substring(cursor, t[0]))).append("<mark>")
             .append(Html.esc(texto.substring(t[0], t[1]))).append("</mark>");
            cursor = t[1];
        }
        return s.append(Html.esc(texto.substring(cursor))).toString();
    }
}
