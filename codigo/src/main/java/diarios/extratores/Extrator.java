package diarios.extratores;

import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;

public abstract class Extrator {

    private final TipoFato tipo;

    protected Extrator(TipoFato tipo) {
        this.tipo = tipo;
    }

    public TipoFato getTipo() {
        return tipo;
    }

    public abstract ArrayList<Fato> extrair(String texto);

    protected Fato criar(String valor, int inicio, int fim) {
        return new Fato(tipo, valor, inicio, fim);
    }

    protected static boolean ehDigito(char c) {
        return c >= '0' && c <= '9';
    }

    protected static int contarDigitos(String texto, int posicao) {
        int n = 0;
        while (posicao + n < texto.length() && ehDigito(texto.charAt(posicao + n))) {
            n++;
        }
        return n;
    }

    protected static boolean casaMolde(String texto, int posicao, String molde) {
        if (posicao + molde.length() > texto.length()) {
            return false;
        }
        for (int i = 0; i < molde.length(); i++) {
            char esperado = molde.charAt(i);
            char achado = texto.charAt(posicao + i);
            if (esperado == '9' ? !ehDigito(achado) : achado != esperado) {
                return false;
            }
        }
        return true;
    }

    private static final String COM_ACENTO = "çãáâàéêíóôõú";
    private static final String SEM_ACENTO = "caaaaeeiooou";

    /** Troca as letras minusculas acentuadas. Uma passada so: e chamado em textos enormes. */
    public static String semAcento(String s) {
        char[] letras = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'à') {
                continue;
            }
            int p = COM_ACENTO.indexOf(c);
            if (p >= 0) {
                if (letras == null) {
                    letras = s.toCharArray();
                }
                letras[i] = SEM_ACENTO.charAt(p);
            }
        }
        return letras == null ? s : new String(letras);
    }
}
