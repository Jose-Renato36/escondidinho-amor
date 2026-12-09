package diarios.modelo;

/** Conferencias usadas pelos construtores: um objeto com dado impossivel nao chega a existir. */
public final class Exigir {

    private Exigir() {
    }

    /** Texto que precisa ter algo escrito. */
    public static String preenchido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " não pode ficar em branco");
        }
        return valor;
    }

    /** Pode estar vazio, mas nao pode ser null. */
    public static <T> T presente(T valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }
        return valor;
    }

    /** Posicao dentro de um texto: nunca menor que zero. */
    public static int naoNegativo(int valor, String campo) {
        if (valor < 0) {
            throw new IllegalArgumentException(campo + " não pode ser negativo: " + valor);
        }
        return valor;
    }
}
