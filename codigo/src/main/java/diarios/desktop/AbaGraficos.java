package diarios.desktop;

import diarios.analise.Rotulos;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.persistencia.Banco;
import java.sql.SQLException;
import java.util.ArrayList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Graficos alimentados por consultas SQL no banco (GROUP BY), nao por lacos em Java. */
public class AbaGraficos implements Aba {

    private static final int FORNECEDORES_NO_GRAFICO = 8;
    private static final String TITULO = "Gráficos";

    private final Banco banco;
    private final Acervo acervo;
    private final Navegador navegador;
    private final VBox caixa = new VBox(16);
    private final Node conteudo;

    AbaGraficos(Banco banco, Acervo acervo, Navegador navegador) {
        this.banco = banco;
        this.acervo = acervo;
        this.navegador = navegador;
        caixa.setPadding(new Insets(20, 24, 24, 24));
        caixa.setMaxWidth(1100);
        ScrollPane rolagem = new ScrollPane(caixa);
        rolagem.setFitToWidth(true);
        conteudo = rolagem;
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Compare valores num relance. Passe o mouse numa barra para ver mais.";
    }

    @Override
    public Node getConteudo() {
        return conteudo;
    }

    @Override
    public void atualizar() {
        caixa.getChildren().clear();
        try {
            ArrayList<String> onde = acervo.municipiosDaVisao();
            String de = acervo.periodo().getDe();
            String ate = acervo.periodo().getAte();
            if (banco.valorPorMunicipio(onde, de, ate).isEmpty()) {
                caixa.getChildren().add(Estilo.vazio("Sem contratações para comparar",
                        "Mude o filtro no alto da tela ou busque mais diários.",
                        Estilo.botaoPrincipal("Buscar diários", () -> navegador.abrirColeta(acervo.uf()))));
                return;
            }
            caixa.getChildren().addAll(porMunicipio(banco.valorPorMunicipio(onde, de, ate)),
                    porEmpresa(banco.maioresFornecedores(FORNECEDORES_NO_GRAFICO, onde, de, ate)),
                    qualidade(banco.atosPorDecisao(onde, de, ate)));
        } catch (SQLException e) {
            caixa.getChildren().add(Estilo.vazio("Não consegui montar os gráficos",
                    "Feche o programa, abra de novo e tente outra vez. Detalhe: " + e.getMessage(), null));
        }
    }

    private Node porMunicipio(ArrayList<Object[]> linhas) {
        VBox cartao = cartao("Valor contratado por município", "Soma das contratações encontradas.");
        double maior = numero(linhas.get(0)[1]);
        for (Object[] linha : linhas) {
            int quantas = (int) numero(linha[2]);
            cartao.getChildren().add(Estilo.barra(Rotulos.municipio(String.valueOf(linha[0])),
                    Contrato.formatarReal(numero(linha[1])), numero(linha[1]) / maior,
                    Rotulos.plural(quantas, "contratação", "contratações"), () -> navegador.abrirContratos(null)));
        }
        return cartao;
    }

    private Node porEmpresa(ArrayList<Object[]> linhas) {
        VBox cartao = cartao("Empresas com maior valor", "Somado por CNPJ. Clique para ver a empresa.");
        double maior = numero(linhas.get(0)[2]);
        for (Object[] linha : linhas) {
            String cnpj = String.valueOf(linha[0]);
            String lido = linha[1] == null ? null : String.valueOf(linha[1]);
            cartao.getChildren().add(Estilo.barra(acervo.nomeDaEmpresa(cnpj, lido),
                    Contrato.formatarReal(numero(linha[2])), numero(linha[2]) / maior,
                    "CNPJ " + cnpj + " · " + Rotulos.plural((int) numero(linha[3]), "contratação", "contratações"),
                    () -> navegador.abrirEmpresas(cnpj)));
        }
        return cartao;
    }

    /** Uma barra dividida: quanto da leitura e confiavel, com a contagem escrita embaixo. */
    private Node qualidade(ArrayList<Object[]> linhas) {
        VBox cartao = cartao("Quanto da leitura é confiável",
                "Atos marcados como \"Conferir\" têm poucos dados: leia o original antes de usar.");
        double total = 0;
        for (Object[] linha : linhas) {
            total += numero(linha[1]);
        }
        GridPane faixa = new GridPane();
        faixa.setHgap(2);
        GridPane legenda = new GridPane();
        legenda.setHgap(20);
        int coluna = 0;
        for (Object[] linha : linhas) {
            Decisao d = Decisao.valueOf(String.valueOf(linha[0]));
            double parte = numero(linha[1]) * 100 / total;
            ColumnConstraints largura = new ColumnConstraints();
            largura.setPercentWidth(parte);
            faixa.getColumnConstraints().add(largura);
            Region pedaco = new Region();
            pedaco.getStyleClass().add("faixa-" + d.name().toLowerCase());
            pedaco.setPrefHeight(18);
            GridPane.setHgrow(pedaco, Priority.ALWAYS);
            faixa.add(pedaco, coluna, 0);
            legenda.add(Estilo.chipDaSituacao(d), coluna, 0);
            legenda.add(Estilo.discreto(Rotulos.plural((int) numero(linha[1]), "ato", "atos")
                    + " (" + Math.round(parte) + "%)"), coluna, 1);
            coluna++;
        }
        cartao.getChildren().addAll(faixa, legenda);
        return cartao;
    }

    private static VBox cartao(String titulo, String explicacao) {
        VBox c = Estilo.cartao(Estilo.titulo(titulo), Estilo.discreto(explicacao));
        c.setSpacing(4);
        return c;
    }

    private static double numero(Object valor) {
        return ((Number) valor).doubleValue();
    }
}
