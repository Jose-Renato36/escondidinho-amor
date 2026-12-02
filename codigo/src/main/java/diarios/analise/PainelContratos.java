package diarios.analise;

import diarios.extratores.ExtratorValor;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PainelContratos {

    private static final String[] SUFIXOS = {
        " LTDA", " S/A", " S.A", " EIRELI", " ME", " EPP", " COOPERATIVA"
    };

    private static final String[] RUIDOS = {
        "denominada ", "denominado ", "empresa ", "contratada ", "contratado ",
        "favor de ", "a ", "o "
    };

    private static final int JANELA_NOME = 220;
    private static final int NOME_MINIMO = 4;
    private static final int NOME_MAXIMO = 70;
    private static final int MAIUSCULAS_MINIMAS = 70;

    public static final String LADO_MUNICIPIO = "LADO_MUNICIPIO";
    public static final String NOTIFICADO = "NOTIFICADO";
    public static final String FORNECEDOR = "FORNECEDOR";
    public static final String INDEFINIDO = "INDEFINIDO";

    private static final String[][] PAPEIS = {
        {"NOTIFICANTE", LADO_MUNICIPIO},
        {"CONTRATANTE", LADO_MUNICIPIO},
        {"NOTIFICADO", NOTIFICADO},
        {"AUTUADO", NOTIFICADO},
        {"CONTRATADA", FORNECEDOR},
        {"CONTRATADO", FORNECEDOR},
        {"DETENTORA", FORNECEDOR},
        {"FAVORECIDO", FORNECEDOR},
        {"VENCEDORA", FORNECEDOR},
        {"ADJUDICAT", FORNECEDOR},
        {"FORNECEDOR", FORNECEDOR},
        {"EMPRESA", FORNECEDOR}
    };

    private static final int JANELA_PAPEL = 320;

    // O fecho ("Belo Horizonte, 23 de marco de 2026", no comeco da linha) encerra uma publicacao.
    // Um mesmo "ato" pode juntar varias, quando o titulo da seguinte nao e reconhecido.
    private static final Pattern FECHO = Pattern.compile(
            "^[ \\t]*\\p{Lu}[\\p{L} ]{2,40}(/[A-Z]{2})?, ?\\d{1,2} de "
            + "(janeiro|fevereiro|março|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)"
            + " de \\d{4}", Pattern.MULTILINE);

    private final ArrayList<Contrato> contratos = new ArrayList<>();
    private final ArrayList<Contrato> descartados = new ArrayList<>();

    public void limpar() {
        contratos.clear();
        descartados.clear();
    }

    public void processar(ArrayList<Diario> diarios) {
        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            for (Ato ato : d.getAtos()) {
                ArrayList<Fato> cnpjs = ato.getFatosDoTipo(TipoFato.CNPJ);
                ArrayList<Fato> valores = ato.getFatosDoTipo(TipoFato.VALOR);
                if (cnpjs.isEmpty() || valores.isEmpty()) {
                    continue;
                }
                ArrayList<Fato> processos = ato.getFatosDoTipo(TipoFato.PROCESSO);
                String processo = processos.isEmpty() ? "-" : processos.get(0).getValor();

                for (Fato cnpj : cnpjs) {
                    Fato valor = maisProximo(d.getTextoLimpo(), valores, cnpj.getInicio());
                    if (valor == null) {
                        continue;
                    }
                    String[] papelENome = papelENomeAntesDe(d.getTextoLimpo(), cnpj.getInicio());

                    Contrato c = new Contrato(d.getMunicipio(), d.getData(),
                            cnpj.getValor(), papelENome[1], papelENome[0],
                            ExtratorValor.paraNumero(valor.getValor()),
                            processo, ato.getIdentidade());

                    if (papelENome[0].equals(FORNECEDOR) || papelENome[0].equals(INDEFINIDO)) {
                        contratos.add(c);
                    } else {
                        descartados.add(c);
                    }
                }
            }
        }
    }

    /** O valor mais perto do CNPJ dentro da mesma publicacao, ou null se ela nao traz valor. */
    private Fato maisProximo(String texto, ArrayList<Fato> valores, int posicao) {
        Fato melhor = null;
        int menorDistancia = Integer.MAX_VALUE;
        for (Fato v : valores) {
            int d = Math.abs(v.getInicio() - posicao);
            if (d < menorDistancia && !haFechoEntre(texto, posicao, v.getInicio())) {
                menorDistancia = d;
                melhor = v;
            }
        }
        return melhor;
    }

    private boolean haFechoEntre(String texto, int a, int b) {
        Matcher m = FECHO.matcher(texto);
        return m.find(Math.min(a, b)) && m.start() < Math.max(a, b);
    }

    private String[] papelENomeAntesDe(String texto, int posicaoCnpj) {
        int de = Math.max(0, posicaoCnpj - JANELA_PAPEL);
        String janela = texto.substring(de, posicaoCnpj).replace('\n', ' ');
        String maiusculo = janela.toUpperCase();

        int ultimaMarca = -1;
        String papel = INDEFINIDO;
        for (String[] par : PAPEIS) {
            int p = maiusculo.lastIndexOf(par[0]);
            if (p > ultimaMarca) {
                ultimaMarca = p;
                papel = par[1];
            }
        }
        if (ultimaMarca < 0) {
            return new String[] {INDEFINIDO, nomeAntesDe(texto, posicaoCnpj)};
        }
        return new String[] {papel, nomeDepoisDaMarca(janela, ultimaMarca)};
    }

    private String nomeDepoisDaMarca(String janela, int marca) {
        int i = marca;
        while (i < janela.length() && janela.charAt(i) != ':' && janela.charAt(i) != ' ') {
            i++;
        }
        while (i < janela.length() && (janela.charAt(i) == ':' || janela.charAt(i) == ' ')) {
            i++;
        }
        String resto = janela.substring(Math.min(i, janela.length()));

        int corte = resto.length();
        String[] paradas = {",", ";", " sito", " SITO", " inscrit", " INSCRIT",
                            "CNPJ", "cnpj", " – ", " - "};
        for (String parada : paradas) {
            int p = resto.indexOf(parada);
            if (p > 0 && p < corte) {
                corte = p;
            }
        }
        String nome = limparBordas(resto.substring(0, corte));
        return nome.length() >= NOME_MINIMO && nome.length() <= NOME_MAXIMO
                ? nome : "(nao identificada)";
    }

    private String limparBordas(String s) {
        String nome = s.trim();
        while (!nome.isEmpty() && !Character.isLetterOrDigit(nome.charAt(0))) {
            nome = nome.substring(1).trim();
        }
        while (!nome.isEmpty() && ":,;-–".indexOf(nome.charAt(nome.length() - 1)) >= 0) {
            nome = nome.substring(0, nome.length() - 1).trim();
        }
        return tirarRestoDePalavra(nome);
    }

    private String tirarRestoDePalavra(String nome) {
        int espaco = nome.indexOf(' ');
        if (espaco < 0 || espaco > 3) {
            return nome;
        }
        String primeira = nome.substring(0, espaco);
        boolean itemDeLista = primeira.endsWith(")") || primeira.endsWith(":")
                || primeira.endsWith(".");
        boolean pedacoDePalavra = primeira.length() <= 2
                && primeira.equals(primeira.toLowerCase());
        return (itemDeLista || pedacoDePalavra) ? nome.substring(espaco + 1).trim() : nome;
    }

    private String nomeAntesDe(String texto, int posicaoCnpj) {
        int de = Math.max(0, posicaoCnpj - JANELA_NOME);
        String antes = texto.substring(de, posicaoCnpj).replace('\n', ' ');
        String maiusculo = antes.toUpperCase();

        int fimDoNome = -1;
        for (String sufixo : SUFIXOS) {
            int p = maiusculo.lastIndexOf(sufixo);
            int fim = p + sufixo.length();
            if (p >= 0 && fim > fimDoNome && terminaAqui(maiusculo, fim)) {
                fimDoNome = fim;
            }
        }
        if (fimDoNome > 0) {
            String nome = limparBordas(recuarNome(antes, fimDoNome));
            if (nome.length() >= NOME_MINIMO) {
                return nome;
            }
        }
        return nomePorSeparador(antes, maiusculo);
    }

    private String nomePorSeparador(String antes, String maiusculo) {
        int marcaCnpj = maiusculo.lastIndexOf("CNPJ");
        String ateMarca = marcaCnpj > 0 ? antes.substring(0, marcaCnpj) : antes;

        int corte = -1;
        for (char sep : new char[] {';', ':', '.'}) {
            corte = Math.max(corte, ateMarca.lastIndexOf(sep));
        }
        String nome = (corte >= 0 ? ateMarca.substring(corte + 1) : ateMarca).trim();
        while (!nome.isEmpty() && ",- ".indexOf(nome.charAt(nome.length() - 1)) >= 0) {
            nome = nome.substring(0, nome.length() - 1).trim();
        }
        nome = limparBordas(nome);
        boolean aceitavel = nome.length() >= NOME_MINIMO && nome.length() <= NOME_MAXIMO
                && pareceRazaoSocial(nome);
        return aceitavel ? nome : "(nao identificada)";
    }

    private boolean terminaAqui(String texto, int posicao) {
        return posicao >= texto.length() || !Character.isLetterOrDigit(texto.charAt(posicao));
    }

    private String recuarNome(String texto, int fimDoNome) {
        int p = fimDoNome;
        int limite = Math.max(0, fimDoNome - NOME_MAXIMO);
        int inicio = fimDoNome;
        while (p > limite) {
            char c = texto.charAt(p - 1);
            boolean parteDoNome = Character.isLetterOrDigit(c) || " &-./".indexOf(c) >= 0;
            if (!parteDoNome) {
                break;
            }
            p--;
            if (c != ' ') {
                inicio = p;
            }
        }
        String nome = texto.substring(inicio, fimDoNome).trim();
        for (String ruido : RUIDOS) {
            if (nome.toLowerCase().startsWith(ruido)) {
                nome = nome.substring(ruido.length()).trim();
            }
        }
        return nome;
    }

    private boolean pareceRazaoSocial(String s) {
        int maiusculas = 0;
        int letras = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) {
                letras++;
                if (Character.isUpperCase(c)) {
                    maiusculas++;
                }
            }
        }
        return letras > 0 && (maiusculas * 100 / letras) >= MAIUSCULAS_MINIMAS;
    }

    public ArrayList<Contrato> getContratos() {
        return contratos;
    }

    public ArrayList<Contrato> getDescartados() {
        return descartados;
    }

    public int contarDescartadosDoPapel(String papel) {
        int n = 0;
        for (Contrato c : descartados) {
            if (c.getPapel().equals(papel)) {
                n++;
            }
        }
        return n;
    }

    public double total() {
        double soma = 0;
        for (Contrato c : contratos) {
            soma += c.getValor();
        }
        return soma;
    }

    /** Fornecedores somados por CNPJ, do que mais recebeu para o que menos recebeu. */
    public ArrayList<Fornecedor> ranking() {
        ArrayList<Fornecedor> fornecedores = new ArrayList<>();
        for (Contrato c : contratos) {
            Fornecedor f = buscar(fornecedores, c.getCnpj());
            if (f == null) {
                f = new Fornecedor(c.getCnpj(), c.getContratada());
                fornecedores.add(f);
            }
            f.somar(c);
        }
        // sort e estavel: empatados ficam na ordem em que apareceram nos diarios
        fornecedores.sort((x, y) -> Double.compare(y.getTotal(), x.getTotal()));
        return fornecedores;
    }

    private static Fornecedor buscar(ArrayList<Fornecedor> lista, String cnpj) {
        for (Fornecedor f : lista) {
            if (f.getCnpj().equals(cnpj)) {
                return f;
            }
        }
        return null;
    }

    public ArrayList<Fornecedor> repeticoes(int minimo) {
        ArrayList<Fornecedor> alertas = new ArrayList<>();
        for (Fornecedor f : ranking()) {
            if (f.getContratos() >= minimo) {
                alertas.add(f);
            }
        }
        return alertas;
    }
}
