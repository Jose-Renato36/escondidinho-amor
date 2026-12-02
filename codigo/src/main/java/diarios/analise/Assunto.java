package diarios.analise;

import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.TipoFato;

/**
 * Do que trata um ato. O titulo manda quando e claro ("Extrato do contrato", "Notificacao");
 * so depois o programa procura palavras no texto.
 */
public class Assunto {

    public static final String CONTRATACAO = "CONTRATACAO";
    public static final String PESSOAL = "PESSOAL";
    public static final String NORMA = "NORMA";
    public static final String ORCAMENTO = "ORCAMENTO";
    public static final String LICITACAO = "LICITACAO";
    public static final String NOTIFICACAO = "NOTIFICACAO";
    public static final String OUTRO = "OUTRO";

    private static final String[] TITULO_NOTIFICACAO = {
        "notificacao", "ato de notificacao", "termo de intimacao", "edital de notificacao",
        "edital autos", "edital de intimacao"
    };

    private static final String[] TITULO_CONTRATO = {
        "contrato", "aditivo", "apostila", "patrocinio", "execucao cultural", "ajuste de contas",
        "convenio", "termo de fomento", "termo de colaboracao", "ata de registro de precos"
    };

    private static final String[] TITULO_LICITACAO = {
        "pregao", "licitacao", "homologacao", "adjudicacao", "chamamento publico",
        "dispensa eletronica", "concorrencia"
    };

    private static final String[] MARCAS_PESSOAL = {
        "nomear", "nomeia", "nomeado", "exonerar", "exonera", "designar", "designa", "designado",
        "conceder licenca", "aposentadoria", "cargo em comissao", "ferias regulamentares"
    };

    private static final String[] MARCAS_ORCAMENTO = {
        "credito adicional", "credito suplementar", "credito especial",
        "abre credito", "suplementacao"
    };

    private static final String[] MARCAS_LICITACAO = {
        "homologa", "adjudica", "pregao", "licitacao", "dispensa de licitacao",
        "inexigibilidade", "concorrencia", "chamamento publico"
    };

    private static final String[] MARCAS_NORMA = {
        "fica alterad", "ficam alterad", "passa a vigorar", "passam a vigorar",
        "fica revogad", "ficam revogad", "nova redacao", "decreta:", "resolve:"
    };

    /** Calcula uma vez por ato: as telas perguntam isso o tempo todo. */
    public static String de(Ato ato) {
        String assunto = ato.getAssunto();
        if (assunto == null) {
            assunto = classificar(ato);
            ato.guardarAssunto(assunto);
        }
        return assunto;
    }

    private static String classificar(Ato ato) {
        String titulo = Extrator.semAcento(ato.getTitulo().toLowerCase());
        String especie = ato.getEspecie();
        boolean temDinheiro = !ato.getFatosDoTipo(TipoFato.VALOR).isEmpty();
        boolean temEmpresa = !ato.getFatosDoTipo(TipoFato.CNPJ).isEmpty();

        for (String comeco : TITULO_NOTIFICACAO) {
            if (titulo.startsWith(comeco)) {
                return NOTIFICACAO;
            }
        }
        boolean extratoOuTermo = titulo.startsWith("extrato") || titulo.startsWith("termo");
        if (extratoOuTermo && contem(titulo, TITULO_CONTRATO)) {
            return CONTRATACAO;
        }
        if (contem(titulo, TITULO_LICITACAO)) {
            return LICITACAO;
        }

        String texto = Extrator.semAcento(ato.getTexto().toLowerCase());
        // "notificado:" e o jeito das multas; a palavra solta aparece em muita portaria
        if (texto.contains("notificado:") && (texto.contains("multa") || texto.contains("penalidade"))) {
            return NOTIFICACAO;
        }
        if (temEmpresa && temDinheiro) {
            return CONTRATACAO;
        }
        if (contem(texto, MARCAS_ORCAMENTO)) {
            return ORCAMENTO;
        }
        if (contem(texto, MARCAS_PESSOAL)) {
            return PESSOAL;
        }
        if (contem(texto, MARCAS_LICITACAO) || especie.equals("EDITAL")) {
            return LICITACAO;
        }
        if (contem(texto, MARCAS_NORMA)
                && (especie.equals("DECRETO") || especie.equals("LEI") || especie.equals("RESOLUCAO")
                    || especie.equals("LEI COMPLEMENTAR") || especie.equals("PORTARIA"))) {
            return NORMA;
        }
        return OUTRO;
    }

    private static boolean contem(String texto, String[] marcas) {
        for (String m : marcas) {
            if (texto.contains(m)) {
                return true;
            }
        }
        return false;
    }
}
