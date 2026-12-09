package diarios.desktop.controller;

import diarios.desktop.Aba;
import diarios.desktop.Estilo;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Controller da Ajuda: o unico trabalho e procurar no glossario. */
public class AjudaController implements Aba {

    @FXML private ScrollPane raiz;
    @FXML private TextField busca;
    @FXML private VBox termos;

    private final List<String[]> glossario = lerGlossario();

    @FXML
    private void initialize() {
        busca.textProperty().addListener((o, antes, agora) -> filtrar());
        filtrar();
    }

    private void filtrar() {
        String palavra = busca.getText().trim().toLowerCase();
        termos.getChildren().clear();
        for (String[] par : glossario) {
            if (palavra.isEmpty() || (par[0] + " " + par[1]).toLowerCase().contains(palavra)) {
                termos.getChildren().add(new VBox(2, Estilo.titulo(par[0]), Estilo.texto(par[1])));
            }
        }
        if (termos.getChildren().isEmpty()) {
            termos.getChildren().add(Estilo.discreto("Nenhum termo com essa palavra."));
        }
    }

    /** Cada linha do arquivo: termo = explicacao. Linhas com # sao comentarios. */
    private static List<String[]> lerGlossario() {
        List<String[]> lista = new ArrayList<>();
        try (InputStream entrada = AjudaController.class.getResourceAsStream("/diarios/glossario.txt")) {
            if (entrada == null) {
                return lista;
            }
            for (String linha : new String(entrada.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                int sep = linha.indexOf('=');
                if (!linha.startsWith("#") && sep > 0) {
                    lista.add(new String[] {linha.substring(0, sep).trim(), linha.substring(sep + 1).trim()});
                }
            }
        } catch (IOException e) {
            System.out.println("aviso: não consegui ler o glossário: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public String getTitulo() {
        return "Ajuda";
    }

    @Override
    public String getDescricao() {
        return "Como usar o programa e o que significam as palavras dos diários.";
    }

    @Override
    public Node getConteudo() {
        return raiz;
    }

    @Override
    public void focarBusca() {
        busca.requestFocus();
    }

    @Override
    public void atualizar() {
    }
}
