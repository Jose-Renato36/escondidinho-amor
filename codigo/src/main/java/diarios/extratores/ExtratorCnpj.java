package diarios.extratores;

import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.List;

public class ExtratorCnpj extends Extrator {

    private static final String MOLDE = "99.999.999/9999-99";
    private static final String SEPARADORES = "./-";

    public ExtratorCnpj() {
        super(TipoFato.CNPJ);
    }

    @Override
    public List<Fato> extrair(String texto) {
        List<Fato> achados = new ArrayList<>();
        for (int i = 0; i < texto.length(); i++) {
            if (!ehDigito(texto.charAt(i)) || (i > 0 && ehDigito(texto.charAt(i - 1)))) {
                continue;
            }
            StringBuilder cnpj = new StringBuilder(MOLDE.length());
            int fim = medir(texto, i, cnpj);
            if (fim > 0 && (fim >= texto.length() || !ehDigito(texto.charAt(fim)))) {
                achados.add(criar(cnpj.toString(), i, fim));
                i = fim - 1;
            }
        }
        return achados;
    }

    private int medir(String texto, int inicio, StringBuilder cnpj) {
        int p = inicio;
        for (int k = 0; k < MOLDE.length(); k++) {
            if (k > 0 && SEPARADORES.indexOf(MOLDE.charAt(k - 1)) >= 0) {
                p = pularQuebraDeLinha(texto, p);
            }
            char esperado = MOLDE.charAt(k);
            if (p >= texto.length()
                    || (esperado == '9' ? !ehDigito(texto.charAt(p)) : texto.charAt(p) != esperado)) {
                return -1;
            }
            cnpj.append(texto.charAt(p));
            p++;
        }
        return p;
    }

    private int pularQuebraDeLinha(String texto, int posicao) {
        int p = posicao;
        boolean quebrou = false;
        while (p < texto.length() && Character.isWhitespace(texto.charAt(p))) {
            quebrou = quebrou || texto.charAt(p) == '\n';
            p++;
        }
        return quebrou ? p : posicao;
    }
}
