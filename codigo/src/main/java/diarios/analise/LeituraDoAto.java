package diarios.analise;

import diarios.extratores.Extrator;
import diarios.modelo.Acao;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.Fato;
import diarios.modelo.Relacao;
import diarios.modelo.TipoFato;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class LeituraDoAto {

    private static final String[][] PESSOAL = {
        {"exonera", "exoneração"}, {"nomea", "nomeação"}, {"nomeia", "nomeação"},
        {"designa", "designação"}, {"aposentadoria", "aposentadoria"},
        {"licenca", "concessão de licença"}, {"ferias", "férias"}
    };

    private static final String[][] LICITACAO = {
        {"homologa", "homologação"}, {"adjudica", "adjudicação"},
        {"pregao", "pregão"}, {"dispensa de licitacao", "dispensa de licitação"},
        {"inexigibilidade", "inexigibilidade"}, {"chamamento publico", "chamamento público"},
        {"concorrencia", "concorrência"}
    };

    private final PainelContratos painel;
    private final GrafoNormas grafo;

    public LeituraDoAto(PainelContratos painel, GrafoNormas grafo) {
        this.painel = painel;
        this.grafo = grafo;
    }

    public String ler(Ato ato, String dataDoDiario) {
        String texto = Extrator.semAcento(ato.getTexto().toLowerCase());
        String assunto = Assunto.de(ato);
        StringBuilder s = new StringBuilder();

        if (assunto.equals(Assunto.CONTRATACAO)) {
            s.append(lerContratacao(ato));
        } else if (assunto.equals(Assunto.NORMA)) {
            s.append(lerNorma(ato));
        } else if (assunto.equals(Assunto.PESSOAL)) {
            s.append("Ato de pessoal: ").append(primeiraMarca(texto, PESSOAL, "movimentação de servidor"))
             .append(".");
        } else if (assunto.equals(Assunto.LICITACAO)) {
            s.append("Ato de licitação: ").append(primeiraMarca(texto, LICITACAO, "procedimento licitatório"))
             .append(".");
        } else if (assunto.equals(Assunto.ORCAMENTO)) {
            s.append(lerOrcamento(ato));
        } else if (assunto.equals(Assunto.NOTIFICACAO)) {
            int multados = contratosDoAto(painel.getDescartados(), ato).size();
            s.append("Notificação, intimação ou multa")
             .append(multados > 0 ? " envolvendo " + multados + " CNPJ(s)" : "")
             .append("; não conta como contratação.");
        } else {
            s.append("Ato sem categoria reconhecida; ").append(ato.getFatos().size())
             .append(" dado(s) encontrado(s).");
        }

        // um ato de outro assunto tambem pode mexer numa norma: isso nao pode sumir da leitura
        List<String> mudancas = mudancas(ato);
        if (!assunto.equals(Assunto.NORMA) && !mudancas.isEmpty()) {
            s.append(" Também ").append(String.join(", ", mudancas)).append(".");
        }

        if (texto.contains("entra em vigor na data de sua publicacao")
                || texto.contains("entra em vigor na data da sua publicacao")) {
            s.append(" Vale desde a publicação (").append(Rotulos.data(dataDoDiario)).append(").");
        }
        if (ato.getDecisao() == Decisao.DUVIDOSO) {
            s.append(" Atenção: confira no texto, pois há ").append(ato.getMotivo()).append(".");
        }
        return s.toString();
    }

    private String lerContratacao(Ato ato) {
        List<Contrato> doAto = contratosDoAto(painel.getContratos(), ato);
        if (doAto.isEmpty()) {
            List<Contrato> multas = contratosDoAto(painel.getDescartados(), ato);
            if (!multas.isEmpty()) {
                return "Notificação ou multa envolvendo " + multas.size()
                        + " CNPJ(s); não conta como contratação.";
            }
            if (ato.getFatosDoTipo(TipoFato.CNPJ).isEmpty()) {
                List<Fato> citados = ato.getFatosDoTipo(TipoFato.VALOR);
                return "Contrato ou termo sem o CNPJ da empresa no texto, por isso não entra no total."
                        + (citados.isEmpty() ? "" : " Primeiro valor citado: " + citados.get(0).getValor() + ".");
            }
            return "Menciona empresa e valor, mas não deu para confirmar uma contratação.";
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Contrato c : doAto) {
            total = total.add(c.getValor());
        }
        Contrato principal = doAto.get(0);
        for (Contrato c : doAto) {
            if (c.getValor().compareTo(principal.getValor()) > 0) {
                principal = c;
            }
        }
        StringBuilder s = new StringBuilder();
        if (doAto.size() == 1) {
            s.append("Contrata ").append(quem(principal)).append(" por ")
             .append(Contrato.formatarReal(total)).append(".");
        } else {
            s.append(doAto.size()).append(" contratações somando ")
             .append(Contrato.formatarReal(total)).append("; a maior com ")
             .append(quem(principal)).append(".");
        }
        if (!principal.getProcesso().equals("-")) {
            s.append(" Processo ").append(principal.getProcesso()).append(".");
        }
        return s.toString();
    }

    private String quem(Contrato c) {
        if (c.getContratada().startsWith("(")) {
            return "a empresa de CNPJ " + c.getCnpj() + " (nome não identificado)";
        }
        return c.getContratada() + " (" + c.getCnpj() + ")";
    }

    /** "altera Portaria nº 074", uma por norma que este ato mexe. */
    private List<String> mudancas(Ato ato) {
        List<String> acoes = new ArrayList<>();
        for (Relacao r : grafo.getArestas()) {
            if (r.getOrigem().equals(ato.getIdentidade()) && r.getAcao() != Acao.CITA) {
                String frase = Rotulos.acao(r.getAcao()) + " " + Rotulos.norma(r.getAlvo());
                if (!acoes.contains(frase)) {
                    acoes.add(frase);
                }
            }
        }
        return acoes;
    }

    private String lerNorma(Ato ato) {
        List<String> acoes = mudancas(ato);
        int citacoes = 0;
        for (Relacao r : grafo.getArestas()) {
            if (r.getOrigem().equals(ato.getIdentidade()) && r.getAcao() == Acao.CITA) {
                citacoes++;
            }
        }
        if (acoes.isEmpty()) {
            return "Ato normativo que cria regra própria; cita " + citacoes
                    + " norma(s) como fundamento.";
        }
        return "Ato normativo que " + String.join(", ", acoes) + ".";
    }

    private String lerOrcamento(Ato ato) {
        List<Fato> valores = ato.getFatosDoTipo(TipoFato.VALOR);
        if (valores.isEmpty()) {
            return "Ato de orçamento (crédito ou dotação), sem valor identificado.";
        }
        return "Ato de orçamento que movimenta " + valores.get(0).getValor() + ".";
    }

    private List<Contrato> contratosDoAto(List<Contrato> lista, Ato ato) {
        List<Contrato> achados = new ArrayList<>();
        for (Contrato c : lista) {
            if (c.getIdentidadeAto().equals(ato.getIdentidade())) {
                achados.add(c);
            }
        }
        return achados;
    }

    private String primeiraMarca(String texto, String[][] marcas, String padrao) {
        for (String[] par : marcas) {
            if (texto.contains(par[0])) {
                return par[1];
            }
        }
        return padrao;
    }
}
