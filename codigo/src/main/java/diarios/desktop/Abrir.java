package diarios.desktop;

import javafx.application.Application;

public class Abrir {

    public static void main(String[] args) {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
        Application.launch(Janela.class, args);
    }
}
