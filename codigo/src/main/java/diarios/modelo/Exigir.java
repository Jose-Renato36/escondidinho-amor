package diarios.modelo;

public final class Exigir {

    private Exigir() {
    }

    public static String preenchido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " não pode ficar em branco");
        }
        return valor;
    }

    public static <T> T presente(T valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }
        return valor;
    }

    public static int naoNegativo(int valor, String campo) {
        if (valor < 0) {
            throw new IllegalArgumentException(campo + " não pode ser negativo: " + valor);
        }
        return valor;
    }
}
