package diarios.servidor;

import diarios.analise.Rotulos;
import diarios.etapas.Privacidade;
import diarios.extratores.Extrator;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Como usar, o glossario (glossario.txt) e como o programa leu cada diario. */
class PaginaAjuda implements Pagina {

    private static final int LIMITE_DO_TEXTO = 200_000;

    private final Contexto contexto;
    private final List<String[]> glossario = lerGlossario();

    PaginaAjuda(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/ajuda";
    }

    @Override
    public String titulo() {
        return "Ajuda";
    }

    @Override
    public String descricao() {
        return "Como usar o programa, o que significam as palavras e como cada diário foi lido.";
    }

    @Override
    public String icone() {
        return "M8 0 A8 8 0 1 0 8.01 0 Z M7 11 H9 V13 H7 Z M5 6 C5 2 11 2 11 6 C11 8 9 8 9 10 H7 "
                + "C7 7.5 9 7.5 9 6 C9 4.5 7 4.5 7 6 Z";
    }

    @Override
    public boolean usaFiltro() {
        return false;
    }

    /** Cada linha do arquivo: termo = explicacao. Linhas com # sao comentarios. */
    static List<String[]> lerGlossario() {
        List<String[]> lista = new ArrayList<>();
        try (InputStream entrada = PaginaAjuda.class.getResourceAsStream("/diarios/glossario.txt")) {
            if (entrada == null) {
                return lista;
            }
            for (String linha : new String(entrada.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                int sep = linha.indexOf('=');
                if (!linha.startsWith("#") && sep > 0) {
                    lista.add(new String[] {linha.substring(0, sep).trim(), linha.substring(sep + 1).trim()});
                }
            }
        } catch (IOException e) {
            System.out.println("aviso: nao consegui ler o glossario: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public String montar(Pedido p) {
        StringBuilder h = new StringBuilder("<div class=\"estreito\">");
        h.append("<section class=\"cartao\"><h3>Como usar</h3><ol>")
         .append("<li>Em <b>Início</b>, veja o resumo e clique num número para saber o que ele conta.</li>")
         .append("<li>No alto, escolha <b>estado, município e período</b>; vale para todas as páginas.</li>")
         .append("<li>Em <b>Contratos</b>, escolha uma linha e confira o trecho do diário ao lado.</li>")
         .append("<li>Em <b>Empresas</b>, consulte a Receita para ver os dados oficiais e os sinais de atenção.</li>")
         .append("<li>Em <b>Buscar diários</b>, marque municípios e baixe publicações novas.</li></ol></section>")
         .append("<section class=\"cartao\"><h3>Dá para confiar nos números?</h3><p>O programa lê o texto por regras ")
         .append("fixas, sem inteligência artificial. Ele pode deixar passar um contrato ou ler o valor errado, ")
         .append("principalmente em tabelas.</p><p>Por isso cada contrato mostra o trecho original. Antes de citar ")
         .append("um número ou o nome de uma empresa, leia o trecho.</p></section>");

        h.append("<h3>Glossário</h3>").append(Html.busca(caminho(), "", p.p("q"), "Procurar uma palavra no glossário", ""))
         .append("<dl class=\"glossario\">");
        String palavra = Extrator.semAcento(p.p("q").toLowerCase());
        int achados = 0;
        for (String[] par : glossario) {
            if (palavra.isEmpty() || Extrator.semAcento((par[0] + " " + par[1]).toLowerCase()).contains(palavra)) {
                h.append("<dt>").append(Html.esc(par[0])).append("</dt><dd>").append(Html.esc(par[1])).append("</dd>");
                achados++;
            }
        }
        h.append("</dl>").append(achados == 0 ? "<p class=\"sub\">Nenhum termo com essa palavra.</p>" : "");
        diarios(h);
        return h.append("</div>").toString();
    }

    private void diarios(StringBuilder h) {
        h.append("<h3>Como o programa leu cada diário</h3><table><thead><tr><th>Diário</th><th>Linhas descartadas</th>")
         .append("<th>Títulos descartados</th><th>Atos</th><th>Confiáveis</th><th>Conferir</th></tr></thead><tbody>");
        for (Diario d : contexto.app.getDiarios()) {
            h.append("<tr><td><a href=\"/diario?arquivo=").append(Html.esc(Formulario.codificar(d.getArquivo())))
             .append("\">").append(Html.esc(Rotulos.municipio(d.getMunicipio()) + " · " + Rotulos.data(d.getData())))
             .append("</a><span class=\"sub pequeno\">").append(Html.esc(d.getArquivo())).append("</span></td>");
            if (d.isUtilizavel()) {
                h.append("<td>").append(d.getLinhasRemovidas()).append(" de ").append(d.getLinhasOriginais())
                 .append("</td><td>").append(d.getTitulosDescartados()).append(" de ").append(d.getTitulosCandidatos())
                 .append("</td><td>").append(d.getAtos().size()).append("</td><td>").append(d.contar(Decisao.ACEITO))
                 .append("</td><td>").append(d.contar(Decisao.DUVIDOSO)).append("</td></tr>");
            } else {
                h.append("<td colspan=\"5\" class=\"sub\">Não lido: ").append(Html.esc(d.getMotivoRecusa())).append("</td></tr>");
            }
        }
        h.append("</tbody></table>");
    }

    /** O texto de um diario, limpo e bruto, com CPF mascarado. */
    String diario(String arquivo) {
        Diario d = contexto.app.diarioDoArquivo(arquivo);
        if (d == null) {
            return Html.vazio("Diário não encontrado", "Ele pode ter sido removido da pasta.",
                    Html.botao("Voltar para a Ajuda", caminho(), false));
        }
        return "<div class=\"estreito\">" + Html.botao("‹ Voltar", caminho(), false)
                + "<section class=\"cartao\"><h3>Texto limpo (o que o programa lê)</h3><pre class=\"texto\">"
                + Html.esc(cortar(Privacidade.mascararCpf(d.getTextoLimpo()))) + "</pre></section>"
                + "<details class=\"cartao\"><summary>Texto bruto (como veio do arquivo)</summary><pre class=\"texto\">"
                + Html.esc(cortar(Privacidade.mascararCpf(d.getTextoBruto()))) + "</pre></details></div>";
    }

    private static String cortar(String s) {
        return s.length() <= LIMITE_DO_TEXTO ? s : s.substring(0, LIMITE_DO_TEXTO) + "\n\n[... cortado para exibição ...]";
    }
}
