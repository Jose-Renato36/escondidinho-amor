package diarios.analise;

import diarios.extratores.ExtratorValor;
import diarios.modelo.Ato;
import diarios.modelo.Fato;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decide qual valor do ato pertence a um CNPJ e diz como chegou nele. A regra base e "o mais
 * perto"; as excecoes existem porque cada uma ja criou um contrato errado nos diarios reais.
 */
public class EscolhaDoValor {

    public static final String AO_LADO = "valor mais próximo do CNPJ na mesma publicação";
    public static final String TOTAL_ROTULADO = "total indicado pelo próprio texto, em uma lista de itens";
    public static final String HOMOLOGADO = "coluna \"homologado\" da tabela de fornecedores";

    /** O resultado: o numero, os trechos do texto que o sustentam e a explicacao. */
    public static final class Escolha {
        private final BigDecimal valor;
        private final List<int[]> trechos;
        private final String como;

        private Escolha(BigDecimal valor, List<int[]> trechos, String como) {
            this.valor = valor;
            this.trechos = trechos;
            this.como = como;
        }

        public BigDecimal getValor()          { return valor; }
        public List<int[]> getTrechos()       { return Collections.unmodifiableList(trechos); }
        public String getComo()               { return como; }
    }

    private static final int SEM_DIFERENCA = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    // O fecho ("Belo Horizonte, 23 de marco de 2026", no comeco da linha) encerra uma publicacao.
    // Um mesmo "ato" pode juntar varias, quando o titulo da seguinte nao e reconhecido.
    private static final Pattern FECHO = Pattern.compile(
            "^[ \\t]*\\p{Lu}[\\p{L} ]{2,40}(/[A-Z]{2})?, ?\\d{1,2} de "
            + "(janeiro|fevereiro|março|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)"
            + " de \\d{4}", Pattern.MULTILINE);

    private static final Pattern ROTULO_UNITARIO = Pattern.compile(
            "(valor[ /]hora|valor unitário|preço unitário)( de)?:?\\s*$", SEM_DIFERENCA);
    private static final Pattern ROTULO_TOTAL = Pattern.compile(
            "(valor global|valor total|total global|valor da adjudicação)[^0-9\\n]{0,40}$", SEM_DIFERENCA);

    // tabela "Fornecedor | Estimado | Homologado | Diferenca": os numeros vem sem "R$"
    private static final Pattern CABECALHO_HOMOLOGACAO = Pattern.compile("Estimado\\s+Homologado\\s+Diferença");
    private static final String NUMERO = "(\\d{1,3}(?:\\.\\d{3})*,\\d{2})";
    private static final Pattern TRES_COLUNAS = Pattern.compile(NUMERO + "\\s+" + NUMERO + "\\s+" + NUMERO);

    private static final Pattern LOTE = Pattern.compile("\\blotes?\\b", SEM_DIFERENCA);
    private static final Pattern SO_LIGACAO = Pattern.compile("^[\\s,;]*(e)?\\s*$");

    private static final int JANELA_ROTULO = 70;
    private static final int JANELA_TABELA = 220;
    private static final int PRIMEIRO_LOTE = 110;
    private static final int ENTRE_LOTES = 80;

    private final String texto;
    private final List<Integer> fechos;
    private final Ato ato;
    private final String atoMinusculo;
    private final List<Integer> cabecalhosDeTabela;
    private final List<Fato> valores;
    private final List<Fato> cnpjs;

    /** @param fechos posicoes dos fechos do diario, de fechosDe(): calculadas uma vez por diario */
    EscolhaDoValor(String textoDoDiario, List<Integer> fechos, Ato ato,
                   List<Fato> cnpjs, List<Fato> valores) {
        this.texto = textoDoDiario;
        this.fechos = fechos;
        this.ato = ato;
        this.atoMinusculo = ato.getTexto().toLowerCase();
        this.cabecalhosDeTabela = finsDe(CABECALHO_HOMOLOGACAO, ato.getTexto());
        this.cnpjs = cnpjs;
        this.valores = valores;
    }

    /** Onde cada ocorrencia termina, para procurar uma vez so e nao a cada CNPJ. */
    private static List<Integer> finsDe(Pattern padrao, String texto) {
        List<Integer> fins = new ArrayList<>();
        Matcher m = padrao.matcher(texto);
        while (m.find()) {
            fins.add(m.end());
        }
        return fins;
    }

    static List<Integer> fechosDe(String textoDoDiario) {
        List<Integer> posicoes = new ArrayList<>();
        Matcher m = FECHO.matcher(textoDoDiario);
        while (m.find()) {
            posicoes.add(m.start());
        }
        return posicoes;
    }

    /** O valor do contrato daquele CNPJ, ou null se a publicacao dele nao traz um. */
    Escolha para(Fato cnpj) {
        Escolha tabela = naTabelaDeHomologacao(cnpj);
        if (tabela != null) {
            return tabela;
        }
        Escolha lotes = somaDosLotes(cnpj);
        if (lotes != null) {
            return lotes;
        }
        Fato melhor = null;
        int menorDistancia = Integer.MAX_VALUE;
        for (Fato v : valores) {
            int d = Math.abs(v.getInicio() - cnpj.getInicio());
            if (d < menorDistancia && mesmaPublicacao(cnpj.getInicio(), v.getInicio())
                    && !ehPrecoUnitario(v) && !substituido(v)) {
                menorDistancia = d;
                melhor = v;
            }
        }
        if (melhor == null) {
            return null;
        }
        // numa tabela de itens o vizinho e o total de uma linha: o total rotulado vale mais
        if (vemDepoisDeUnitario(melhor) && unicaEmpresaNaPublicacao(cnpj)) {
            Fato total = totalRotulado(cnpj);
            if (total != null) {
                return de(cnpj, total, TOTAL_ROTULADO);
            }
        }
        return de(cnpj, melhor, AO_LADO);
    }

    private Escolha de(Fato cnpj, Fato valor, String como) {
        List<int[]> trechos = new ArrayList<>();
        trechos.add(new int[] {cnpj.getInicio(), cnpj.getFim()});
        trechos.add(new int[] {valor.getInicio(), valor.getFim()});
        return new Escolha(ExtratorValor.paraNumero(valor.getValor()), trechos, como);
    }

    /** CNPJ citado so no trecho "onde se le" de uma retificacao: o texto antigo, que deixou de valer. */
    boolean substituido(Fato f) {
        int ate = f.getInicio() - ato.getPosicao();
        int antigo = atoMinusculo.lastIndexOf("onde se lê", ate);
        return antigo >= 0 && antigo > atoMinusculo.lastIndexOf("leia-se", ate);
    }

    private Escolha naTabelaDeHomologacao(Fato cnpj) {
        int posicaoNoAto = cnpj.getInicio() - ato.getPosicao();
        int fimDoCabecalho = -1;
        for (int fim : cabecalhosDeTabela) {
            if (fim <= posicaoNoAto) {
                fimDoCabecalho = fim;
            }
        }
        if (fimDoCabecalho < 0) {
            return null;
        }
        // "Totais" fecha a tabela: um CNPJ depois disso ja esta em outro trecho
        int totais = ato.getTexto().indexOf("Totais", fimDoCabecalho);
        if (totais >= 0 && totais < posicaoNoAto) {
            return null;
        }
        int ate = Math.min(texto.length(), cnpj.getFim() + JANELA_TABELA);
        Matcher colunas = TRES_COLUNAS.matcher(texto).region(cnpj.getFim(), ate);
        if (!colunas.find()) {
            return null;
        }
        List<int[]> trechos = new ArrayList<>();
        trechos.add(new int[] {cnpj.getInicio(), cnpj.getFim()});
        trechos.add(new int[] {colunas.start(2), colunas.end(2)});
        return new Escolha(ExtratorValor.paraNumero(colunas.group(2)), trechos, HOMOLOGADO);
    }

    /**
     * "Fulana (CNPJ x) - Lote 01 com valor de R$ a, Lote 02 com valor de R$ b; Beltrana (CNPJ y)...":
     * os lotes de cada empresa vem DEPOIS do CNPJ dela, e o contrato e a soma deles.
     */
    private Escolha somaDosLotes(Fato cnpj) {
        List<int[]> trechos = new ArrayList<>();
        trechos.add(new int[] {cnpj.getInicio(), cnpj.getFim()});
        BigDecimal soma = BigDecimal.ZERO;
        int cursor = cnpj.getFim();
        for (Fato v : valores) {
            if (v.getInicio() < cursor) {
                continue;
            }
            String entre = texto.substring(cursor, v.getInicio());
            boolean primeiro = trechos.size() == 1;
            boolean continua = entre.length() <= (primeiro ? PRIMEIRO_LOTE : ENTRE_LOTES)
                    && (LOTE.matcher(entre).find() || (!primeiro && SO_LIGACAO.matcher(entre).matches()))
                    && !temCnpjEntre(cursor, v.getInicio())
                    && mesmaPublicacao(cnpj.getInicio(), v.getInicio());
            if (!continua) {
                break;
            }
            soma = soma.add(ExtratorValor.paraNumero(v.getValor()));
            trechos.add(new int[] {v.getInicio(), v.getFim()});
            cursor = v.getFim();
        }
        int lotes = trechos.size() - 1;
        if (lotes == 0) {
            return null;
        }
        return new Escolha(soma, trechos,
                lotes == 1 ? "valor do lote vencido" : "soma de " + lotes + " lotes vencidos");
    }

    private boolean temCnpjEntre(int de, int ate) {
        for (Fato c : cnpjs) {
            if (c.getInicio() >= de && c.getInicio() < ate) {
                return true;
            }
        }
        return false;
    }

    private boolean mesmaPublicacao(int a, int b) {
        int de = Math.min(a, b);
        int ate = Math.max(a, b);
        for (int fecho : fechos) {
            if (fecho >= de) {
                return fecho >= ate;
            }
        }
        return true;
    }

    /** Preco unitario: vem rotulado assim, ou e o primeiro de um par "R$ unitario R$ total". */
    private boolean ehPrecoUnitario(Fato v) {
        if (ROTULO_UNITARIO.matcher(trechoAntes(v)).find()) {
            return true;
        }
        int p = v.getFim();
        while (p < texto.length() && (texto.charAt(p) == ' ' || texto.charAt(p) == '\t'
                || texto.charAt(p) == ' ')) {
            p++;
        }
        return texto.startsWith("R$", p);
    }

    private boolean vemDepoisDeUnitario(Fato v) {
        for (Fato outro : valores) {
            if (outro.getFim() <= v.getInicio() && v.getInicio() - outro.getFim() < 4
                    && texto.substring(outro.getFim(), v.getInicio()).isBlank()) {
                return true;
            }
        }
        return false;
    }

    private boolean unicaEmpresaNaPublicacao(Fato cnpj) {
        for (Fato outro : cnpjs) {
            if (!outro.getValor().equals(cnpj.getValor())
                    && mesmaPublicacao(cnpj.getInicio(), outro.getInicio())) {
                return false;
            }
        }
        return true;
    }

    private Fato totalRotulado(Fato cnpj) {
        for (Fato v : valores) {
            if (v.getInicio() > cnpj.getInicio() && mesmaPublicacao(cnpj.getInicio(), v.getInicio())
                    && ROTULO_TOTAL.matcher(trechoAntes(v)).find()) {
                return v;
            }
        }
        return null;
    }

    private String trechoAntes(Fato v) {
        return texto.substring(Math.max(0, v.getInicio() - JANELA_ROTULO), v.getInicio());
    }
}
