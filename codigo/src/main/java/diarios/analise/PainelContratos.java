package diarios.analise;

import diarios.extratores.ExtratorCnpj;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private final List<Contrato> contratos = new ArrayList<>();
    private final List<Contrato> descartados = new ArrayList<>();

    public void limpar() {
        contratos.clear();
        descartados.clear();
    }

    public void processar(List<Diario> diarios) {
        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            List<Integer> fechos = EscolhaDoValor.fechosDe(d.getTextoLimpo());
            Map<String, Contrato> jaVistos = new HashMap<>();
            for (Ato ato : d.getAtos()) {
                List<Fato> cnpjs = ato.getFatosDoTipo(TipoFato.CNPJ);
                if (cnpjs.isEmpty()) {
                    continue;
                }
                List<Fato> valores = ato.getFatosDoTipo(TipoFato.VALOR);
                List<Fato> processos = ato.getFatosDoTipo(TipoFato.PROCESSO);
                String processo = processos.isEmpty() ? "-" : processos.get(0).getValor();

                EscolhaDoValor escolha = new EscolhaDoValor(d.getTextoLimpo(), fechos, ato, cnpjs, valores);
                for (Fato cnpj : cnpjs) {
                    EscolhaDoValor.Escolha valor = escolha.substituido(cnpj) ? null : escolha.para(cnpj);
                    if (valor == null) {
                        continue;
                    }
                    String[] papelENome = papelENomeAntesDe(d.getTextoLimpo(), cnpj.getInicio());
                    papelENome[1] = nomeDeMei(semCabecalhoDeTabela(papelENome[1]), d.getTextoLimpo(), cnpj);

                    Contrato c = new Contrato(d.getMunicipio(), d.getData(),
                            cnpj.getValor(), papelENome[1], papelENome[0],
                            valor.getValor(), processo, ato.getIdentidade());
                    c.anotarLeitura(valor.getTrechos(), valor.getComo());

                    if (!papelENome[0].equals(FORNECEDOR) && !papelENome[0].equals(INDEFINIDO)) {
                        descartados.add(c);
                        continue;
                    }
                    // mesma empresa, mesmo valor, mesmo diario, outro ato: ata e homologacao
                    // da mesma compra. Conta uma vez e guarda onde mais saiu.
                    String chave = c.getCnpj() + "|" + c.getValor();
                    Contrato anterior = jaVistos.get(chave);
                    if (anterior != null && !anterior.getIdentidadeAto().equals(c.getIdentidadeAto())) {
                        anterior.tambemPublicadoEm(c.getIdentidadeAto());
                    } else {
                        jaVistos.put(chave, c);
                        contratos.add(c);
                    }
                }
            }
        }
    }

    private static final String SEM_NOME = "(nao identificada)";
    private static final int FIM_DO_TRECHO = 100;

    // palavras de cabecalho de tabela que grudam no nome da primeira empresa da lista
    private static final Pattern CABECALHO_NO_NOME = Pattern.compile(
            "^.*\\b(Diferença|DIFERENÇA|Homologado|HOMOLOGADO|QUANTIDADE|UNITÁRIO|GLOBAL)\\b\\s*");

    private String semCabecalhoDeTabela(String nome) {
        // o espaco inseparavel dos PDFs escapa do trim()
        String limpo = CABECALHO_NO_NOME.matcher(nome.replace('\u00a0', ' ')).replaceFirst("").trim();
        return limpo.length() >= NOME_MINIMO ? limpo : SEM_NOME;
    }

    /**
     * O microempreendedor (MEI) e registrado com os oito primeiros numeros do proprio CNPJ antes
     * do nome da pessoa: "11.222.333 FULANA DE TAL". Como os numeros tem de bater com o CNPJ,
     * este nome vale mais que o das outras regras.
     */
    private String nomeDeMei(String nomeLido, String texto, Fato cnpj) {
        String digitos = cnpj.getValor().replaceAll("\\D", "");
        Pattern mei = Pattern.compile("(?<![\\d./])" + digitos.substring(0, 2) + "\\.?"
                + digitos.substring(2, 5) + "\\.?" + digitos.substring(5, 8)
                + " +(\\p{Lu}[\\p{L}' .-]{4,90}?) *(?=[,;(]| [-–] |(?i:inscrit|cnpj|cpf))");
        String antes = texto.substring(Math.max(0, cnpj.getInicio() - JANELA_PAPEL), cnpj.getInicio())
                .replace('\n', ' ').replace('\u00a0', ' ');
        String nome = nomeLido;
        Matcher achado = mei.matcher(antes);
        while (achado.find()) {
            nome = achado.group(1).trim().replaceAll(" +", " "); // vale o mais perto do CNPJ
        }
        return nome;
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
            return new String[] {INDEFINIDO, seFaltarNome(nomeAntesDe(texto, posicaoCnpj, de), janela)};
        }
        // numa lista de vencedoras a palavra vale para todas, mas o nome depois dela e o da
        // primeira: se ha outro CNPJ no meio, o nome deste esta entre os dois
        // no texto com as quebras de linha, para achar tambem o CNPJ quebrado
        int outroCnpj = fimDoUltimoCnpj(texto.substring(de, posicaoCnpj));
        if (outroCnpj > ultimaMarca) {
            String entre = janela.substring(outroCnpj);
            return new String[] {papel, seFaltarNome(nomeAntesDe(texto, posicaoCnpj, de + outroCnpj), entre)};
        }
        return new String[] {papel, seFaltarNome(nomeDepoisDaMarca(janela, ultimaMarca), janela)};
    }

    // o texto colado antes do CNPJ: "... Fulana Ltda - CNPJ nº " ou "destinada à OSC Fulana, CNPJ: "
    private static final Pattern LIGACAO_ATE_O_CNPJ = Pattern.compile(
            "[\\s,:(\\-–]*((inscrit\\p{L}* (no|sob) o )?(CPF/)?CNPJ(/MF)?( sob o)?( n[º°o.]*)?[\\s:]*)?$");
    private static final Pattern NOME_COM_SUFIXO = Pattern.compile(
            "((?:[\\p{Lu}0-9][\\p{L}0-9&.'-]*|e|de|do|da|em)(?: +(?:[\\p{Lu}0-9&][\\p{L}0-9&.'/-]*|e|de|do|da|em|-)){0,9}"
            + " +(?:LTDA\\.?(?: ?- ?ME\\.?)?|Ltda\\.?|EIRELI|S/A|S\\.A\\.?))$");
    private static final Pattern ENTIDADE = Pattern.compile("\\bOSC +([^,;]{4,90})$");

    /** Quando as regras de papel nao acham nome, tenta o que esta encostado no CNPJ. */
    private String seFaltarNome(String nome, String antesDoCnpj) {
        if (!nome.equals(SEM_NOME)) {
            return nome;
        }
        String limpo = LIGACAO_ATE_O_CNPJ.matcher(antesDoCnpj).replaceFirst("").replaceAll(" +", " ");
        Matcher entidade = ENTIDADE.matcher(limpo);
        if (entidade.find()) {
            return limparBordas(entidade.group(1));
        }
        // so o final interessa; procurar no trecho inteiro sai caro
        Matcher comSufixo = NOME_COM_SUFIXO.matcher(limpo.substring(Math.max(0, limpo.length() - FIM_DO_TRECHO)));
        return comSufixo.find() ? comSufixo.group(1).trim() : SEM_NOME;
    }

    private String nomeDepoisDaMarca(String janela, int marca) {
        int i = marca;
        while (i < janela.length() && janela.charAt(i) != ':' && janela.charAt(i) != ' ') {
            i++;
        }
        while (i < janela.length() && (janela.charAt(i) == ':' || janela.charAt(i) == ' ')) {
            i++;
        }
        // "Item 01 – Fulana Ltda" e "(licitante vencedora): Fulana": o nome vem depois disso
        String resto = janela.substring(Math.min(i, janela.length()))
                .replaceFirst("^\\([^)]*\\)\\s*:?\\s*", "")
                .replaceFirst("^(?i)(item|itens|lote)s? [\\d ,ae]+[–-]\\s*", "");

        int corte = resto.length();
        String[] paradas = {",", ";", " (", " sito", " SITO", " inscrit", " INSCRIT",
                            "CNPJ", "cnpj", " – ", " - "};
        for (String parada : paradas) {
            int p = resto.indexOf(parada);
            if (p > 0 && p < corte) {
                corte = p;
            }
        }
        String nome = limparBordas(resto.substring(0, corte));
        return nome.length() >= NOME_MINIMO && nome.length() <= NOME_MAXIMO
                ? nome : SEM_NOME;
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

    private int fimDoUltimoCnpj(String janela) {
        List<Fato> outros = new ExtratorCnpj().extrair(janela);
        return outros.isEmpty() ? -1 : outros.get(outros.size() - 1).getFim();
    }

    private String nomeAntesDe(String texto, int posicaoCnpj, int limite) {
        int de = Math.max(limite, posicaoCnpj - JANELA_NOME);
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
        while (!nome.isEmpty() && ",- (".indexOf(nome.charAt(nome.length() - 1)) >= 0) {
            nome = nome.substring(0, nome.length() - 1).trim();
        }
        nome = limparBordas(nome);
        boolean aceitavel = nome.length() >= NOME_MINIMO && nome.length() <= NOME_MAXIMO
                && pareceRazaoSocial(nome);
        return aceitavel ? nome : SEM_NOME;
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

    /** Um painel so com o que veio destes atos (usado pelos filtros de estado e periodo). */
    public PainelContratos recortar(Set<String> atos) {
        PainelContratos menor = new PainelContratos();
        for (Contrato c : contratos) {
            if (atos.contains(c.getIdentidadeAto())) {
                menor.contratos.add(c);
            }
        }
        for (Contrato c : descartados) {
            if (atos.contains(c.getIdentidadeAto())) {
                menor.descartados.add(c);
            }
        }
        return menor;
    }

    public List<Contrato> getContratos() {
        return Collections.unmodifiableList(contratos);
    }

    public List<Contrato> getDescartados() {
        return Collections.unmodifiableList(descartados);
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

    public BigDecimal total() {
        BigDecimal soma = BigDecimal.ZERO;
        for (Contrato c : contratos) {
            soma = soma.add(c.getValor());
        }
        return soma;
    }

    /** Fornecedores somados por CNPJ, do que mais recebeu para o que menos recebeu. */
    public List<Fornecedor> ranking() {
        List<Fornecedor> fornecedores = new ArrayList<>();
        for (Contrato c : contratos) {
            Fornecedor f = buscar(fornecedores, c.getCnpj());
            if (f == null) {
                f = new Fornecedor(c.getCnpj(), c.getContratada());
                fornecedores.add(f);
            }
            f.somar(c);
        }
        // sort e estavel: empatados ficam na ordem em que apareceram nos diarios
        fornecedores.sort((x, y) -> y.getTotal().compareTo(x.getTotal()));
        return fornecedores;
    }

    private static Fornecedor buscar(List<Fornecedor> lista, String cnpj) {
        for (Fornecedor f : lista) {
            if (f.getCnpj().equals(cnpj)) {
                return f;
            }
        }
        return null;
    }

    public List<Fornecedor> repeticoes(int minimo) {
        List<Fornecedor> alertas = new ArrayList<>();
        for (Fornecedor f : ranking()) {
            if (f.getContratos() >= minimo) {
                alertas.add(f);
            }
        }
        return alertas;
    }
}
