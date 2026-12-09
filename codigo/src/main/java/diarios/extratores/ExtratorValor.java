package diarios.extratores;

import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class ExtratorValor extends Extrator {

    public ExtratorValor() {
        super(TipoFato.VALOR);
    }

    @Override
    public List<Fato> extrair(String texto) {
        List<Fato> achados = new ArrayList<>();
        int i = texto.indexOf("R$");
        while (i >= 0) {
            int fim = medir(texto, i);
            if (fim > 0) {
                achados.add(criar(texto.substring(i, fim), i, fim));
                i = texto.indexOf("R$", fim);
            } else {
                i = texto.indexOf("R$", i + 2);
            }
        }
        return achados;
    }

    private int medir(String texto, int inicioRS) {
        int p = inicioRS + 2;
        while (p < texto.length() && (texto.charAt(p) == ' ' || texto.charAt(p) == ' ')) {
            p++;
        }
        if (contarDigitos(texto, p) == 0) {
            return -1;
        }
        while (p < texto.length() && (ehDigito(texto.charAt(p)) || texto.charAt(p) == '.')) {
            p++;
        }
        boolean temCentavos = p + 2 < texto.length() && texto.charAt(p) == ','
                && ehDigito(texto.charAt(p + 1)) && ehDigito(texto.charAt(p + 2));
        if (!temCentavos) {
            return -1;
        }
        boolean digitoExtra = p + 3 < texto.length() && ehDigito(texto.charAt(p + 3));
        return digitoExtra ? -1 : p + 3;
    }

    /** "R$ 1.234,50" vira 1234.50, sempre com duas casas. */
    public static BigDecimal paraNumero(String valorTexto) {
        StringBuilder limpo = new StringBuilder();
        for (int i = 0; i < valorTexto.length(); i++) {
            char c = valorTexto.charAt(i);
            if (c >= '0' && c <= '9') {
                limpo.append(c);
            } else if (c == ',') {
                limpo.append('.');
            }
        }
        try {
            return new BigDecimal(limpo.toString()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return new BigDecimal("0.00");
        }
    }
}
