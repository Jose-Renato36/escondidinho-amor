package diarios.desktop;

import atlantafx.base.theme.PrimerLight;
import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.desktop.controller.JanelaController;
import diarios.persistencia.Banco;
import java.io.IOException;
import java.sql.SQLException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Janela desktop (JavaFX): abre o banco, carrega janela.fxml e mostra. Usa a mesma Aplicacao
 * do painel web: a logica de leitura, analise e coleta nao foi duplicada, so ganhou outra tela.
 */
public class Janela extends Application {

    private final Aplicacao app = new Aplicacao();
    private Banco banco;
    private JanelaController controle;

    @Override
    public void start(Stage palco) throws IOException {
        abrirBanco();
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        Rotulos.conhecer(app.getFontes().todas());

        FXMLLoader leitor = new FXMLLoader(Janela.class.getResource("/diarios/fxml/janela.fxml"));
        Parent raiz = leitor.load();
        controle = leitor.getController();
        controle.iniciar(app, banco, endereco -> getHostServices().showDocument(endereco));

        Rectangle2D util = Screen.getPrimary().getVisualBounds();
        TamanhoDaJanela tamanho = TamanhoDaJanela.para(util.getWidth(), util.getHeight());
        if (tamanho.isMaximizada()) {
            raiz.getStyleClass().add("compacta");
        }
        Scene cena = new Scene(raiz, tamanho.getLargura(), tamanho.getAltura());
        cena.getStylesheets().add(Estilo.css());
        controle.registrarAtalhos(cena);
        palco.setTitle("Diários Oficiais — o que as prefeituras publicaram");
        palco.setMinWidth(tamanho.getLarguraMinima());
        palco.setMinHeight(tamanho.getAlturaMinima());
        palco.setScene(cena);
        palco.setMaximized(tamanho.isMaximizada());
        palco.show();
        palco.focusedProperty().addListener((o, antes, focada) -> {
            if (focada) {
                controle.aoVoltarParaAJanela();
            }
        });
        controle.lerDiarios();
    }

    private void abrirBanco() {
        try {
            banco = Banco.emArquivo(Banco.ARQUIVO_PADRAO);
        } catch (SQLException e) {
            System.out.println("aviso: sem banco em arquivo (" + e.getMessage() + "); usando memória");
            try {
                banco = Banco.emMemoria();
            } catch (SQLException ex) {
                throw new IllegalStateException("SQLite indisponível", ex);
            }
        }
    }

    @Override
    public void stop() throws Exception {
        if (controle != null) {
            controle.encerrar();
        }
        if (banco != null) {
            banco.close();
        }
    }
}
