package diarios.servidor;

import diarios.analise.Rotulos;
import diarios.modelo.Decisao;
import java.util.Locale;

/** Pedacos de HTML que varias paginas repetem. Todo texto vindo dos diarios passa por esc(). */
final class Html {

    private Html() {
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder saida = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> saida.append("&amp;");
                case '<' -> saida.append("&lt;");
                case '>' -> saida.append("&gt;");
                case '"' -> saida.append("&quot;");
                case '\'' -> saida.append("&#39;");
                default -> saida.append(c);
            }
        }
        return saida.toString();
    }

    /** @param tipo "ok", "aviso", "ruim" ou "neutro" */
    static String chip(String texto, String tipo) {
        return "<span class=\"chip chip-" + tipo + "\">" + esc(texto) + "</span>";
    }

    static String chipDaSituacao(Decisao d) {
        String tipo = switch (d) {
            case ACEITO -> "ok";
            case DUVIDOSO -> "aviso";
            case REJEITADO -> "ruim";
        };
        return "<span class=\"chip chip-" + tipo + "\" title=\"" + esc(Rotulos.explicacao(d)) + "\">"
                + esc(Rotulos.situacao(d)) + "</span>";
    }

    static String botao(String texto, String destino, boolean principal) {
        return "<a class=\"botao" + (principal ? " principal" : "") + "\" href=\"" + esc(destino) + "\">"
                + esc(texto) + "</a>";
    }

    /** O que mostrar quando nao ha nada: diz por que e o que fazer. */
    static String vazio(String titulo, String explicacao, String acoes) {
        return "<div class=\"vazio\"><strong>" + esc(titulo) + "</strong><p class=\"sub\">" + esc(explicacao)
                + "</p><div class=\"acoes centro\">" + acoes + "</div></div>";
    }

    /**
     * Barra horizontal com nome e valor escritos.
     * @param parte fracao do maior valor, de 0 a 1
     */
    static String barra(String nome, String valor, double parte, String detalhe, String destino) {
        String largura = String.format(Locale.ROOT, "%.1f", Math.max(0.6, Math.min(1, parte) * 100));
        return "<a class=\"barra\" href=\"" + esc(destino) + "\" title=\"" + esc(detalhe) + "\">"
                + "<span class=\"barra-nome\">" + esc(nome) + "</span>"
                + "<span class=\"barra-trilho\"><span class=\"barra-cheia\" style=\"width:" + largura
                + "%\"></span></span><strong class=\"barra-valor\">" + esc(valor) + "</strong></a>";
    }

    /** Campo de busca que envia ao apertar Enter, mantendo os filtros em campos escondidos. */
    static String busca(String caminho, String escondidos, String valor, String dica, String extras) {
        return "<form class=\"busca\" method=\"get\" action=\"" + caminho + "\">" + escondidos
                + "<input type=\"search\" name=\"q\" value=\"" + esc(valor) + "\" placeholder=\"" + esc(dica)
                + "\" aria-label=\"" + esc(dica) + "\">" + extras
                + "<button class=\"botao\">Buscar</button></form>";
    }

    static String escondido(String nome, String valor) {
        return valor.isEmpty() ? ""
                : "<input type=\"hidden\" name=\"" + nome + "\" value=\"" + esc(valor) + "\">";
    }

    static String opcao(String valor, String rotulo, String escolhido) {
        return "<option value=\"" + esc(valor) + "\"" + (valor.equals(escolhido) ? " selected" : "") + ">"
                + esc(rotulo) + "</option>";
    }

    /** Linha "rotulo: valor" de uma ficha; valor vazio nao aparece. */
    static String dado(String rotulo, String valor) {
        return valor == null || valor.isBlank() ? ""
                : "<dt>" + esc(rotulo) + "</dt><dd>" + esc(valor) + "</dd>";
    }
}
