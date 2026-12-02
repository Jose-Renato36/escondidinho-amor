package diarios.desktop;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Como usar e o que significam as palavras. O glossario fica em glossario.txt, facil de editar. */
public class AbaAjuda implements Aba {

    private static final String TITULO = "Ajuda";

    private final TextField busca = Estilo.busca("Procurar uma palavra no glossário");
    private final VBox termos = new VBox(10);
    private final ArrayList<String[]> glossario = lerGlossario();
    private final Node conteudo;

    AbaAjuda() {
        VBox comoUsar = Estilo.cartao(Estilo.titulo("Como usar"),
                Estilo.texto("1.  Em Início, veja o resumo e clique num número para saber o que ele conta."),
                Estilo.texto("2.  Em Contratos, escolha uma linha e confira o trecho do diário à direita."),
                Estilo.texto("3.  Em Empresas, consulte a Receita para ver os dados oficiais e os sinais de atenção."),
                Estilo.texto("4.  Em Buscar diários, marque municípios e baixe publicações novas."));

        VBox confianca = Estilo.cartao(Estilo.titulo("Dá para confiar nos números?"),
                Estilo.texto("O programa lê o texto por regras fixas, sem inteligência artificial. Ele pode "
                        + "deixar passar um contrato ou ler o valor errado, principalmente em tabelas."),
                Estilo.texto("Por isso cada contrato mostra o trecho original. Antes de citar um número ou "
                        + "o nome de uma empresa, leia o trecho."));

        VBox atalhos = Estilo.cartao(Estilo.titulo("Atalhos do teclado"),
                Estilo.texto("Ctrl + 1 a Ctrl + 8: muda de tela."),
                Estilo.texto("Ctrl + F: vai para o campo de busca da tela."),
                Estilo.texto("Enter ou dois cliques numa norma: abre a publicação."));

        busca.textProperty().addListener((o, a, b) -> filtrar());
        VBox caixa = new VBox(14, comoUsar, confianca, atalhos, Estilo.titulo("Glossário"), busca, termos);
        caixa.setPadding(new Insets(20, 24, 24, 24));
        caixa.setMaxWidth(900);
        ScrollPane rolagem = new ScrollPane(caixa);
        rolagem.setFitToWidth(true);
        conteudo = rolagem;
        filtrar();
    }

    private void filtrar() {
        String palavra = busca.getText().trim().toLowerCase();
        termos.getChildren().clear();
        for (String[] par : glossario) {
            if (palavra.isEmpty() || (par[0] + " " + par[1]).toLowerCase().contains(palavra)) {
                Label termo = Estilo.titulo(par[0]);
                termos.getChildren().add(new VBox(2, termo, Estilo.texto(par[1])));
            }
        }
        if (termos.getChildren().isEmpty()) {
            termos.getChildren().add(Estilo.discreto("Nenhum termo com essa palavra."));
        }
    }

    /** Cada linha do arquivo: termo = explicacao. Linhas com # sao comentarios. */
    static ArrayList<String[]> lerGlossario() {
        ArrayList<String[]> lista = new ArrayList<>();
        try (InputStream entrada = AbaAjuda.class.getResourceAsStream("/diarios/glossario.txt")) {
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
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Como usar o programa e o que significam as palavras dos diários.";
    }

    @Override
    public Node getConteudo() {
        return conteudo;
    }

    @Override
    public void focarBusca() {
        busca.requestFocus();
    }

    @Override
    public void atualizar() {
    }
}
