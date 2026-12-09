package diarios.modelo;

public class Relacao {

    private final String origem;
    private final Acao acao;
    private final String alvo;

    public Relacao(String origem, Acao acao, String alvo) {
        this.origem = Exigir.preenchido(origem, "origem");
        this.acao = Exigir.presente(acao, "ação");
        this.alvo = Exigir.preenchido(alvo, "alvo");
    }

    public String getOrigem() { return origem; }
    public Acao getAcao()     { return acao; }
    public String getAlvo()   { return alvo; }

    @Override
    public boolean equals(Object outro) {
        if (this == outro) {
            return true;
        }
        if (!(outro instanceof Relacao)) {
            return false;
        }
        Relacao r = (Relacao) outro;
        return origem.equals(r.origem) && acao.equals(r.acao) && alvo.equals(r.alvo);
    }

    @Override
    public int hashCode() {
        return (origem + acao + alvo).hashCode();
    }
}
