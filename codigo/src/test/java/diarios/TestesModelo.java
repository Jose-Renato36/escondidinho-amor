package diarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import diarios.coleta.Municipio;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** As regras que as classes do modelo garantem sozinhas. */
class TestesModelo {

    private static Contrato contrato(String cnpj, BigDecimal valor) {
        return new Contrato("recife", "2026-09-29", cnpj, "EMPRESA", "FORNECEDOR", valor, "-", "ato");
    }

    @Test
    @DisplayName("construtor recusa dado impossivel")
    void construtoresValidam() {
        assertThrows(IllegalArgumentException.class, () -> contrato("", new BigDecimal("10.00")));
        assertThrows(IllegalArgumentException.class, () -> contrato("00.000.000/0001-91", null));
        assertThrows(IllegalArgumentException.class, () -> contrato("00.000.000/0001-91", new BigDecimal("-1.00")));
        assertThrows(IllegalArgumentException.class, () -> new Diario("a.txt", " ", "2026-09-29", "texto"));
        assertThrows(IllegalArgumentException.class, () -> new Ato("recife", "2026-09-29", "", "1", "t", "x", 0));
        assertThrows(IllegalArgumentException.class, () -> new Fato(TipoFato.VALOR, "R$ 1,00", 5, 2));
        assertThrows(IllegalArgumentException.class, () -> new Municipio("1", "", "PE"));
    }

    @Test
    @DisplayName("quem recebe uma lista do modelo nao consegue altera-la")
    void listasSoDeLeitura() {
        Diario diario = new Diario("recife_2026-09-29.txt", "recife", "2026-09-29", "texto");
        Ato ato = new Ato("recife", "2026-09-29", "TERMO", "1", "TERMO 1", "texto", 0);
        diario.adicionarAto(ato);

        assertThrows(UnsupportedOperationException.class, () -> diario.getAtos().clear());
        assertThrows(UnsupportedOperationException.class, () -> ato.getFatos().add(null));
        assertThrows(UnsupportedOperationException.class,
                () -> contrato("00.000.000/0001-91", new BigDecimal("1.00")).getTrechos().add(new int[2]));
        assertEquals(1, diario.getAtos().size(), "o diario continua com o seu ato");
    }
}
