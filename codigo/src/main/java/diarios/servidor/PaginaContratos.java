package diarios.servidor;

import diarios.analise.Prova;
import diarios.analise.Rotulos;
import diarios.empresas.Cnpj;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.persistencia.ExportadorCsv;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A lista de contratacoes; ao lado, a escolhida e a prova no diario. */
class PaginaContratos implements Pagina {

    private final Contexto contexto;

    PaginaContratos(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/contratos";
    }

    @Override
    public String titulo() {
        return "Contratos";
    }

    @Override
    public String descricao() {
        return "Quem foi contratado, por quanto, e o trecho do diário que mostra isso.";
    }

    @Override
    public String icone() {
        return "M3 1 H10 L13 4 V15 H3 Z M5 7 H11 V8.5 H5 Z M5 10.5 H11 V12 H5 Z";
    }

    /** Identifica um contrato no endereco, sem depender da posicao na lista. */
    static String chave(Contrato c) {
        return c.getIdentidadeAto() + "~" + c.getCnpj() + "~" + c.getValor().movePointRight(2).longValue();
    }

    /** Os contratos do recorte que combinam com a busca, na ordem pedida. */
    List<Contrato> listar(Pedido p) {
        String palavra = Extrator.semAcento(p.p("q").toLowerCase());
        String digitos = Cnpj.somenteDigitos(palavra);
        List<Contrato> lista = new ArrayList<>();
        for (Contrato c : p.visao.getPainel().getContratos()) {
            if (palavra.isEmpty()
                    || Extrator.semAcento(contexto.nomeDaEmpresa(c.getCnpj(), c.getContratada()).toLowerCase())
                        .contains(palavra)
                    || (digitos.length() >= 4 && Cnpj.somenteDigitos(c.getCnpj()).contains(digitos))) {
                lista.add(c);
            }
        }
        Comparator<Contrato> ordem = switch (p.p("ord")) {
            case "empresa" -> Comparator.comparing(c -> contexto.nomeDaEmpresa(c.getCnpj(), c.getContratada())
                    .toLowerCase());
            case "data" -> Comparator.comparing(Contrato::getData).reversed();
            default -> Comparator.comparing(Contrato::getValor).reversed();
        };
        lista.sort(ordem);
        return lista;
    }

    String csv(Pedido p) {
        List<String[]> linhas = new ArrayList<>();
        for (Contrato c : listar(p)) {
            linhas.add(new String[] {Rotulos.municipio(c.getMunicipio()), Rotulos.data(c.getData()),
                contexto.nomeDaEmpresa(c.getCnpj(), c.getContratada()), c.getCnpj(),
                String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f", c.getValor()),
                c.getProcesso(), Rotulos.ato(c.getIdentidadeAto())});
        }
        return ExportadorCsv.texto(new String[] {"município", "data", "empresa", "cnpj", "valor",
            "processo", "ato"}, linhas);
    }

    @Override
    public String montar(Pedido p) {
        List<Contrato> lista = listar(p);
        Contrato escolhido = lista.isEmpty() ? null : lista.get(0);
        for (Contrato c : lista) {
            if (chave(c).equals(p.p("c"))) {
                escolhido = c;
            }
        }
        BigDecimal soma = BigDecimal.ZERO;
        for (Contrato c : lista) {
            soma = soma.add(c.getValor());
        }
        StringBuilder h = new StringBuilder("<div class=\"mestre\"><section class=\"lista\">");
        h.append(Html.busca(caminho(), p.escondidos() + Html.escondido("ord", p.p("ord")), p.p("q"),
                "Buscar por empresa ou CNPJ", ""));
        h.append("<div class=\"linha entre\"><span class=\"sub\">")
         .append(Rotulos.plural(lista.size(), "contratação", "contratações")).append("  ·  ")
         .append(Contrato.formatarReal(soma)).append("</span>")
         .append(Html.botao("Exportar planilha", p.url("/contratos.csv", "q", p.p("q"), "ord", p.p("ord")), false))
         .append("</div>");
        if (lista.isEmpty()) {
            h.append(Html.vazio("Nenhuma contratação encontrada", "Mude a busca ou o filtro no alto da página.",
                    Html.botao("Limpar busca", p.url(caminho()), false)));
        } else {
            h.append("<table><thead><tr><th>").append(ordenar(p, "empresa", "Empresa")).append("</th><th class=\"direita\">")
             .append(ordenar(p, "valor", "Valor")).append("</th><th class=\"extra\">").append(ordenar(p, "data", "Data"))
             .append("</th><th class=\"extra\">Município</th></tr></thead><tbody>");
            for (Contrato c : lista) {
                h.append(c == escolhido ? "<tr class=\"escolhido\">" : "<tr>").append("<td><a href=\"")
                 .append(Html.esc(p.url(caminho(), "q", p.p("q"), "ord", p.p("ord"), "c", chave(c)) + "#detalhe"))
                 .append("\"><strong>").append(Html.esc(contexto.nomeDaEmpresa(c.getCnpj(), c.getContratada())))
                 .append("</strong></a><span class=\"sub pequeno\">CNPJ ").append(Html.esc(c.getCnpj()))
                 .append("</span></td><td class=\"direita numero-celula\">").append(Contrato.formatarReal(c.getValor()))
                 .append("</td><td class=\"extra numero-celula\">").append(Rotulos.data(c.getData())).append("</td><td class=\"extra\">")
                 .append(Html.esc(Rotulos.municipio(c.getMunicipio()))).append("</td></tr>");
            }
            h.append("</tbody></table>");
        }
        h.append("</section><aside class=\"detalhe\" id=\"detalhe\">");
        detalhe(h, p, escolhido);
        return h.append("</aside></div>").toString();
    }

    private String ordenar(Pedido p, String chave, String rotulo) {
        boolean atual = chave.equals(p.p("ord")) || (chave.equals("valor") && p.p("ord").isEmpty());
        return "<a href=\"" + Html.esc(p.url(caminho(), "q", p.p("q"), "ord", chave)) + "\">" + rotulo
                + (atual ? " ▾" : "") + "</a>";
    }

    private void detalhe(StringBuilder h, Pedido p, Contrato c) {
        if (c == null) {
            h.append(Html.vazio("Escolha um contrato", "Os detalhes e o trecho do diário aparecem aqui.", ""));
            return;
        }
        String nome = contexto.nomeDaEmpresa(c.getCnpj(), c.getContratada());
        h.append("<h2>").append(Html.esc(nome)).append("</h2><div class=\"valor-grande\">")
         .append(Contrato.formatarReal(c.getValor())).append("</div><dl>")
         .append(Html.dado("CNPJ", c.getCnpj() + (Cnpj.valido(c.getCnpj()) ? "" : "  (número inválido)")))
         .append(Html.dado("Município", Rotulos.municipio(c.getMunicipio())))
         .append(Html.dado("Publicado em", Rotulos.data(c.getData())))
         .append(Html.dado("Processo", c.getProcesso().equals("-") ? "não identificado" : c.getProcesso()))
         .append("</dl><div class=\"acoes\">")
         .append(Html.botao("Ver o ato completo", p.url("/atos", "ato", c.getIdentidadeAto()), true))
         .append(Html.botao("Ver a empresa", p.url("/empresas", "cnpj", c.getCnpj()), false)).append("</div>");
        if (!c.getOutrasPublicacoes().isEmpty()) {
            h.append("<div class=\"cartao faixa-aviso\">O diário publicou esta mesma compra mais de uma vez ")
             .append("(por exemplo, ata e homologação). Ela é contada uma vez só.");
            for (String outra : c.getOutrasPublicacoes()) {
                h.append("<br><a href=\"").append(Html.esc(p.url("/atos", "ato", outra))).append("\">Ver também: ")
                 .append(Html.esc(Rotulos.ato(outra))).append("</a>");
            }
            h.append("</div>");
        }
        prova(h, c);
        if (nome.equals(Rotulos.SEM_NOME)) {
            h.append("<p class=\"sub\">O nome não foi lido no diário. Abra a empresa e consulte a Receita ")
             .append("para descobrir o nome oficial.</p>");
        }
    }

    private void prova(StringBuilder h, Contrato c) {
        Ato ato = contexto.ato(c.getIdentidadeAto());
        Diario diario = ato == null ? null : contexto.diarioDe(ato);
        Prova prova = diario == null ? null : Prova.de(diario, c);
        h.append("<div class=\"cartao\"><h3>O que o diário diz</h3><p class=\"sub\">CNPJ e valor em destaque. ")
         .append("Como o valor foi lido: ").append(Html.esc(c.getComoFoiLido())).append(".</p>");
        if (prova == null) {
            h.append("<p class=\"sub\">Não consegui recortar o trecho; abra o ato completo.</p></div>");
            return;
        }
        h.append("<p class=\"trecho\">… ");
        int cursor = 0;
        for (int[] marca : prova.getMarcas()) {
            h.append(Html.esc(prova.getTrecho().substring(cursor, marca[0]))).append("<mark>")
             .append(Html.esc(prova.getTrecho().substring(marca[0], marca[1]))).append("</mark>");
            cursor = marca[1];
        }
        h.append(Html.esc(prova.getTrecho().substring(cursor))).append(" …</p></div>");
    }
}
