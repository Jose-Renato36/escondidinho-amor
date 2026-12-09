package diarios.servidor;

import diarios.analise.Cobertura;
import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/** A primeira pagina: o essencial do recorte, e cada numero leva ao que ele conta. */
class PaginaInicio implements Pagina {

    private static final int MAIORES = 5;

    private final Contexto contexto;

    PaginaInicio(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/";
    }

    @Override
    public String titulo() {
        return "Início";
    }

    @Override
    public String descricao() {
        return "O que as prefeituras publicaram, em poucos números. Clique em um deles para ver os detalhes.";
    }

    @Override
    public String icone() {
        return "M8 1 L15 7 H13 V15 H9.5 V10.5 H6.5 V15 H3 V7 H1 Z";
    }

    @Override
    public String montar(Pedido p) {
        Cobertura c = p.visao.getCobertura();
        if (c.getTotalAtos() == 0) {
            return semNada(p, c);
        }
        int contratos = p.visao.getPainel().getContratos().size();
        StringBuilder h = new StringBuilder("<div class=\"estreito\">");
        h.append("<h2 class=\"periodo\">").append(Html.esc(periodo(p))).append("</h2><div class=\"numeros\">");
        numero(h, Rotulos.reaisCurto(p.visao.getPainel().total()),
                "em " + Rotulos.plural(contratos, "contratação", "contratações"), "Ver contratos", p.url("/contratos"));
        numero(h, String.valueOf(p.visao.getPainel().ranking().size()), "empresas contratadas",
                "Ver empresas", p.url("/empresas"));
        numero(h, String.valueOf(c.getTotalAtos()), "atos publicados", "Ver atos", p.url("/atos"));
        numero(h, c.getUtilizaveis() + " de " + c.getLidos(), "diários lidos", "Buscar mais", p.url("/buscar"));
        h.append("</div><div class=\"cartao faixa-aviso\">Os dados são lidos automaticamente e podem ter erros. ")
         .append("Antes de citar um número, confira o trecho do diário na página de Contratos.");
        if (c.getRecusados() > 0) {
            h.append(' ').append(Rotulos.plural(c.getRecusados(), "diário não pôde ser lido",
                    "diários não puderam ser lidos")).append(" (PDF escaneado).");
        }
        h.append("</div>");
        if (contratos > 0) {
            if (p.uf.isEmpty()) {
                porEstado(h, p);
            }
            maiores(h, p);
        }
        h.append("<h3>O que chama atenção</h3>");
        for (Achado a : p.visao.getInterpretacao().getAchados()) {
            achado(h, a);
        }
        return h.append("</div>").toString();
    }

    private String semNada(Pedido p, Cobertura c) {
        String buscar = Html.botao("Buscar diários", p.url("/buscar"), true);
        if (!p.temFiltro()) {
            return Html.vazio("Ainda não há diários para mostrar",
                    "Busque os diários mais recentes ou coloque arquivos na pasta dados/diarios.", buscar);
        }
        String onde = p.uf.isEmpty() ? "esse filtro" : Rotulos.estado(p.uf);
        return Html.vazio(c.getRecusados() > 0 ? "Há diário, mas não deu para ler" : "Nenhum diário guardado para " + onde,
                c.getRecusados() > 0 ? "É um PDF escaneado, sem texto." : "Busque publicações desse estado ou volte a ver todos.",
                buscar + Html.botao("Limpar filtros", "/", false));
    }

    private static void numero(StringBuilder h, String valor, String nome, String acao, String destino) {
        h.append("<a class=\"cartao numero\" href=\"").append(Html.esc(destino)).append("\"><strong>")
         .append(Html.esc(valor)).append("</strong><span class=\"sub\">").append(Html.esc(nome))
         .append("</span><span class=\"acao\">").append(Html.esc(acao)).append(" →</span></a>");
    }

    /** "Belo Horizonte, Recife · 11/03/2026 a 29/09/2026" */
    private static String periodo(Pedido p) {
        List<String> municipios = new ArrayList<>();
        SortedSet<String> datas = new TreeSet<>();
        for (Diario d : p.visao.getDiarios()) {
            if (!d.isUtilizavel()) {
                continue;
            }
            String nome = Rotulos.municipio(d.getMunicipio());
            if (!municipios.contains(nome)) {
                municipios.add(nome);
            }
            datas.add(d.getData());
        }
        String onde = municipios.size() > 4 ? municipios.size() + " municípios" : String.join(", ", municipios);
        String quando = datas.size() == 1 ? Rotulos.data(datas.first())
                : Rotulos.data(datas.first()) + " a " + Rotulos.data(datas.last());
        return onde + "  ·  " + quando;
    }

    private static void porEstado(StringBuilder h, Pedido p) {
        Map<String, BigDecimal> total = new TreeMap<>();
        Map<String, Set<String>> municipios = new TreeMap<>();
        for (Diario d : p.visao.getDiarios()) {
            if (!d.isUtilizavel()) {
                continue; // "R$ 0,00" para um diario que nem foi lido enganaria
            }
            String uf = Rotulos.uf(d.getMunicipio());
            total.putIfAbsent(uf, BigDecimal.ZERO);
            municipios.computeIfAbsent(uf, k -> new TreeSet<>()).add(Rotulos.municipio(d.getMunicipio()));
        }
        for (Contrato k : p.visao.getPainel().getContratos()) {
            total.merge(Rotulos.uf(k.getMunicipio()), k.getValor(), BigDecimal::add);
        }
        BigDecimal maior = Collections.max(total.values());
        List<String> ordem = new ArrayList<>(total.keySet());
        ordem.sort((a, b) -> total.get(b).compareTo(total.get(a)));
        h.append("<section class=\"cartao\"><h3>Por estado</h3><p class=\"sub\">Soma só os municípios com ")
         .append("diários guardados, não o estado inteiro. Clique para filtrar.</p>");
        for (String uf : ordem) {
            h.append(Html.barra(Rotulos.estado(uf) + " (" + uf + ")", Contrato.formatarReal(total.get(uf)),
                    maior.signum() == 0 ? 0 : total.get(uf).doubleValue() / maior.doubleValue(), "Municípios: " + String.join(", ", municipios.get(uf)),
                    p.urlComFiltro("/", uf, "", Pedido.nome(p.tipo), "")));
        }
        h.append("</section>");
    }

    private void maiores(StringBuilder h, Pedido p) {
        List<Fornecedor> ranking = p.visao.getPainel().ranking();
        double maior = ranking.get(0).getTotal().doubleValue(); // so para o tamanho das barras
        h.append("<section class=\"cartao\"><h3>Empresas com maior valor contratado</h3>");
        for (int i = 0; i < Math.min(MAIORES, ranking.size()); i++) {
            Fornecedor f = ranking.get(i);
            h.append(Html.barra(contexto.nomeDaEmpresa(f.getCnpj(), f.getNome()), f.getTotalFormatado(),
                    f.getTotal().doubleValue() / maior, "CNPJ " + f.getCnpj() + " · clique para ver a empresa",
                    p.url("/empresas", "cnpj", f.getCnpj())));
        }
        Contrato destaque = p.visao.getPainel().getContratos().get(0);
        for (Contrato k : p.visao.getPainel().getContratos()) {
            if (k.getValor().compareTo(destaque.getValor()) > 0) {
                destaque = k;
            }
        }
        h.append("<div class=\"rodape-cartao\"><span class=\"sub\">Total do período: ")
         .append(Contrato.formatarReal(p.visao.getPainel().total())).append("</span>")
         .append(Html.botao("Ver o maior contrato", p.url("/contratos", "c", PaginaContratos.chave(destaque)), false))
         .append("</div></section>");
    }

    /** O tipo vai escrito na etiqueta: a cor ajuda, mas nao e o unico sinal. */
    private static void achado(StringBuilder h, Achado a) {
        String borda;
        String etiqueta;
        if (Achado.ATENCAO.equals(a.getNivel())) {
            borda = "borda-aviso";
            etiqueta = Html.chip("Vale olhar", "aviso");
        } else if (Achado.LIMITE.equals(a.getNivel())) {
            borda = "borda-neutra";
            etiqueta = Html.chip("Limite da leitura", "neutro");
        } else {
            borda = "borda-ok";
            etiqueta = Html.chip("Para entender", "ok");
        }
        h.append("<article class=\"cartao ").append(borda).append("\"><div class=\"linha\">").append(etiqueta)
         .append("<strong>").append(Html.esc(a.getTitulo())).append("</strong></div><p>")
         .append(Html.esc(a.getFrase())).append("</p><p class=\"sub\">").append(Html.esc(a.getEvidencia()))
         .append("</p></article>");
    }
}
