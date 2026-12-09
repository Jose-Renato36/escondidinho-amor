package diarios.analise;

import diarios.extratores.Extrator;
import diarios.modelo.Acao;
import diarios.modelo.Ato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.Relacao;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GrafoNormas {

    private static final int JANELA_ANTES = 160;
    private static final int JANELA_DEPOIS = 110;
    private static final int TRECHO_FUNDAMENTO = 45;
    private static final int TRECHO_VERBO = 70;
    private static final int TRECHO_DEPOIS = 90;

    private static final String[] FUNDAMENTO = {
        "nos termos d", "conforme", "com base n", "previsto n", "prevista n",
        "de acordo com", "na forma d", "a que se refere", "disposto n", "art."
    };

    private final List<Relacao> arestas = new ArrayList<>();
    private final Set<Relacao> jaVistas = new HashSet<>(); // procurar na lista ficaria lento

    public void limpar() {
        arestas.clear();
        jaVistas.clear();
    }

    public void processar(List<Diario> diarios) {
        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            for (Ato ato : d.getAtos()) {
                for (Fato ref : ato.getFatosDoTipo(TipoFato.REFERENCIA)) {
                    Relacao nova = new Relacao(ato.getIdentidade(),
                            classificar(d.getTextoLimpo(), ref.getInicio(), ref.getFim()),
                            ref.getValor(), ref.getInicio());
                    if (jaVistas.add(nova)) {
                        arestas.add(nova);
                    }
                }
            }
        }
    }

    private Acao classificar(String texto, int inicioCitacao, int fimCitacao) {
        String antes = trecho(texto, Math.max(0, inicioCitacao - JANELA_ANTES), inicioCitacao);
        String depois = trecho(texto, fimCitacao,
                Math.min(texto.length(), fimCitacao + JANELA_DEPOIS));

        String comecoDepois = primeiros(depois, TRECHO_DEPOIS);
        if (comecoDepois.contains("fica revogad") || comecoDepois.contains("ficam revogad")) {
            return Acao.REVOGA;
        }
        if (comecoDepois.contains("passa a vigorar") || comecoDepois.contains("passam a vigorar")) {
            return Acao.ALTERA;
        }

        if (ehFundamento(antes)) {
            return Acao.CITA;
        }

        String fim = ultimos(antes, TRECHO_VERBO);
        if (operou(fim, "revogad", "revoga")) {
            return Acao.REVOGA;
        }
        if (operou(fim, "prorrogad", "prorroga")) {
            return Acao.PRORROGA;
        }
        if (operou(fim, "alterad", "altera") || fim.contains("nova redacao")) {
            return Acao.ALTERA;
        }
        return Acao.CITA;
    }

    private boolean operou(String trecho, String participio, String verbo) {
        return trecho.contains("fica " + participio) || trecho.contains("ficam " + participio)
                || trecho.contains(verbo + " o ") || trecho.contains(verbo + " a ");
    }

    private boolean ehFundamento(String antes) {
        String fim = ultimos(antes, TRECHO_FUNDAMENTO);
        for (String marca : FUNDAMENTO) {
            if (fim.contains(marca)) {
                return true;
            }
        }
        return false;
    }

    private String trecho(String texto, int de, int ate) {
        return Extrator.semAcento(texto.substring(de, ate).toLowerCase().replace('\n', ' '));
    }

    private String primeiros(String s, int n) {
        return s.length() > n ? s.substring(0, n) : s;
    }

    private String ultimos(String s, int n) {
        return s.length() > n ? s.substring(s.length() - n) : s;
    }

    /** Um grafo so com as relacoes que partem destes atos. */
    public GrafoNormas recortar(Set<String> atos) {
        GrafoNormas menor = new GrafoNormas();
        for (Relacao r : arestas) {
            if (atos.contains(r.getOrigem())) {
                menor.arestas.add(r);
                menor.jaVistas.add(r);
            }
        }
        return menor;
    }

    public List<Relacao> getArestas() {
        return Collections.unmodifiableList(arestas);
    }

    public List<Relacao> doTipo(Acao acao) {
        List<Relacao> lista = new ArrayList<>();
        for (Relacao r : arestas) {
            if (r.getAcao() == acao) {
                lista.add(r);
            }
        }
        return lista;
    }

    public List<String[]> maisAlteradas() {
        List<String> alvos = new ArrayList<>();
        List<Integer> contagem = new ArrayList<>();

        for (Relacao r : arestas) {
            if (r.getAcao() == Acao.CITA) {
                continue;
            }
            int i = alvos.indexOf(r.getAlvo());
            if (i < 0) {
                alvos.add(r.getAlvo());
                contagem.add(1);
            } else {
                contagem.set(i, contagem.get(i) + 1);
            }
        }

        List<String[]> linhas = new ArrayList<>();
        boolean[] usado = new boolean[alvos.size()];
        for (int n = 0; n < alvos.size(); n++) {
            int melhor = -1;
            for (int i = 0; i < alvos.size(); i++) {
                if (!usado[i] && (melhor < 0 || contagem.get(i) > contagem.get(melhor))) {
                    melhor = i;
                }
            }
            usado[melhor] = true;
            linhas.add(new String[] {alvos.get(melhor), String.valueOf(contagem.get(melhor))});
        }
        return linhas;
    }

    public List<String> vizinhanca(String norma, int niveis) {
        List<String> visitados = new ArrayList<>();
        List<String> fronteira = new ArrayList<>();
        visitados.add(norma);
        fronteira.add(norma);

        for (int nivel = 0; nivel < niveis && !fronteira.isEmpty(); nivel++) {
            List<String> proxima = new ArrayList<>();
            for (String atual : fronteira) {
                for (Relacao r : arestas) {
                    String outro = null;
                    if (r.getAlvo().equals(atual)) {
                        outro = r.getOrigem();
                    } else if (r.getOrigem().equals(atual)) {
                        outro = r.getAlvo();
                    }
                    if (outro != null && !visitados.contains(outro)) {
                        visitados.add(outro);
                        proxima.add(outro);
                    }
                }
            }
            fronteira = proxima;
        }
        return visitados;
    }
}
