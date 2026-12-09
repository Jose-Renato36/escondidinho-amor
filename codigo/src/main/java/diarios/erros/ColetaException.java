package diarios.erros;

public class ColetaException extends Exception {

    private final boolean valeTentarDeNovo;
    private final long esperaSugeridaMs;

    public ColetaException(String motivo) {
        this(motivo, false, 0);
    }

    public ColetaException(String motivo, boolean valeTentarDeNovo, long esperaSugeridaMs) {
        super(motivo);
        this.valeTentarDeNovo = valeTentarDeNovo;
        this.esperaSugeridaMs = esperaSugeridaMs;
    }

    public boolean podeTentarDeNovo()  { return valeTentarDeNovo; }
    public long getEsperaSugeridaMs()  { return esperaSugeridaMs; }
}
