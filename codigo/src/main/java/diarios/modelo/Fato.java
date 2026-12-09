package diarios.modelo;

public class Fato {

    private final TipoFato tipo;
    private final String valor;
    private final int inicio;
    private final int fim;

    public Fato(TipoFato tipo, String valor, int inicio, int fim) {
        this.tipo = Exigir.presente(tipo, "tipo");
        this.valor = Exigir.preenchido(valor, "valor");
        this.inicio = Exigir.naoNegativo(inicio, "início");
        if (fim < inicio) {
            throw new IllegalArgumentException("o fim (" + fim + ") vem antes do início (" + inicio + ")");
        }
        this.fim = fim;
    }

    public TipoFato getTipo() { return tipo; }
    public String getValor() { return valor; }
    public int getInicio()   { return inicio; }
    public int getFim()      { return fim; }

    public String provar(String textoOriginal, int margem) {
        int de = Math.max(0, inicio - margem);
        int ate = Math.min(textoOriginal.length(), fim + margem);
        return textoOriginal.substring(de, ate).replace('\n', ' ').trim();
    }

    @Override
    public boolean equals(Object outro) {
        if (this == outro) {
            return true;
        }
        if (!(outro instanceof Fato)) {
            return false;
        }
        Fato f = (Fato) outro;
        return tipo.equals(f.tipo) && valor.equals(f.valor);
    }

    @Override
    public int hashCode() {
        return (tipo + "|" + valor).hashCode();
    }

    @Override
    public String toString() {
        return String.format("%-10s %-30s [%d..%d]", tipo, valor, inicio, fim);
    }
}
