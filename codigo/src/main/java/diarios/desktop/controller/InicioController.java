package diarios.desktop.controller;

import diarios.analise.Cobertura;
import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Controller da primeira tela: o essencial do periodo, e cada numero leva ao que ele conta. */
public class InicioController implements Aba {

    private static final int MAIORES = 5;

    @FXML private ScrollPane raiz;
    @FXML private VBox semNada;
    @FXML private Label tituloSemNada;
    @FXML private Label textoSemNada;
    @FXML private Button botaoLimpar;
    @FXML private VBox resumo;
    @FXML private Label periodo;
    @FXML private Button tileContratos;
    @FXML private Button tileEmpresas;
    @FXML private Button tileAtos;
    @FXML private Button tileDiarios;
    @FXML private Label valorTotal;
    @FXML private Label quantasContratacoes;
    @FXML private Label quantasEmpresas;
    @FXML private Label quantosAtos;
    @FXML private Label quantosDiarios;
    @FXML private Label avisoDeLeitura;
    @FXML private VBox porEstado;
    @FXML private VBox barrasDeEstado;
    @FXML private VBox maioresEmpresas;
    @FXML private VBox barrasDeEmpresa;
    @FXML private Label totalDoPeriodo;
    @FXML private VBox achados;

    private Acervo acervo;
    private Navegador navegador;
    private Contrato maiorContrato;

    @FXML
    private void initialize() {
        for (Node parte : List.of(semNada, botaoLimpar, resumo, porEstado, maioresEmpresas)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        semNada.setVisible(false);
        resumo.setVisible(false);
    }

    public void iniciar(Acervo acervo, Navegador navegador) {
        this.acervo = acervo;
        this.navegador = navegador;
    }

    @Override
    public String getTitulo() {
        return "Início";
    }

    @Override
    public String getDescricao() {
        return "O que as prefeituras publicaram, em poucos números. Clique em um deles para ver os detalhes.";
    }

    @Override
    public Node getConteudo() {
        return raiz;
    }

    @Override
    public void atualizar() {
        Cobertura c = acervo.visao().getCobertura();
        semNada.setVisible(c.getTotalAtos() == 0);
        resumo.setVisible(c.getTotalAtos() > 0);
        if (c.getTotalAtos() == 0) {
            mostrarSemNada(c);
            return;
        }
        int contratos = acervo.visao().getPainel().getContratos().size();
        periodo.setText(periodo());
        mostrarNumeros(c, contratos);
        mostrarAvisoDeLeitura(c);

        porEstado.setVisible(acervo.uf() == null && contratos > 0);
        if (porEstado.isVisible()) {
            mostrarPorEstado();
        }
        maioresEmpresas.setVisible(contratos > 0);
        if (contratos > 0) {
            mostrarMaioresEmpresas();
        }
        achados.getChildren().clear();
        for (Achado a : acervo.visao().getInterpretacao().getAchados()) {
            achados.getChildren().add(cartaoDoAchado(a));
        }
    }

    private void mostrarNumeros(Cobertura c, int contratos) {
        valorTotal.setText(Rotulos.reaisCurto(acervo.visao().getPainel().total()));
        quantasContratacoes.setText("em " + Rotulos.plural(contratos, "contratação", "contratações"));
        quantasEmpresas.setText(String.valueOf(acervo.visao().getPainel().ranking().size()));
        quantosAtos.setText(String.valueOf(c.getTotalAtos()));
        quantosDiarios.setText(c.getUtilizaveis() + " de " + c.getLidos());

        // leitores de tela recebem o numero junto com o que o clique faz
        tileContratos.setAccessibleText(valorTotal.getText() + " " + quantasContratacoes.getText() + ". Ver contratos");
        tileEmpresas.setAccessibleText(quantasEmpresas.getText() + " empresas contratadas. Ver empresas");
        tileAtos.setAccessibleText(quantosAtos.getText() + " atos publicados. Ver atos");
        tileDiarios.setAccessibleText(quantosDiarios.getText() + " diários lidos. Buscar mais");
    }

    /** "Belo Horizonte e Recife · 11/03/2026 a 29/09/2026" */
    private String periodo() {
        List<String> municipios = new ArrayList<>();
        String menor = "";
        String maior = "";
        for (Diario d : acervo.visao().getDiarios()) {
            if (!d.isUtilizavel()) {
                continue;
            }
            String nome = Rotulos.municipio(d.getMunicipio());
            if (!municipios.contains(nome)) {
                municipios.add(nome);
            }
            if (menor.isEmpty() || d.getData().compareTo(menor) < 0) {
                menor = d.getData();
            }
            if (d.getData().compareTo(maior) > 0) {
                maior = d.getData();
            }
        }
        String onde = municipios.size() > 4 ? municipios.size() + " municípios"
                : String.join(", ", municipios);
        String quando = menor.equals(maior) ? Rotulos.data(menor) : Rotulos.data(menor) + " a " + Rotulos.data(maior);
        return onde + "  ·  " + quando;
    }

    /** Filtro sem resultado: diz por que e oferece as saidas. */
    private void mostrarSemNada(Cobertura c) {
        botaoLimpar.setVisible(acervo.temFiltro());
        if (!acervo.temFiltro()) {
            tituloSemNada.setText("Ainda não há diários para mostrar");
            textoSemNada.setText("Busque os diários mais recentes ou coloque arquivos na pasta dados/diarios.");
            return;
        }
        String onde = acervo.uf() == null ? "esse filtro" : Rotulos.estado(acervo.uf());
        tituloSemNada.setText(c.getRecusados() > 0
                ? "Há diário, mas não deu para ler" : "Nenhum diário guardado para " + onde);
        textoSemNada.setText(c.getRecusados() > 0
                ? "É um PDF escaneado, sem texto." : "Busque publicações desse estado ou volte a ver todos.");
    }

    /** Uma barra por estado com diarios; clicar filtra o programa inteiro por ele. */
    private void mostrarPorEstado() {
        Map<String, BigDecimal> total = new TreeMap<>();
        Map<String, Set<String>> municipios = new TreeMap<>();
        for (Diario d : acervo.visao().getDiarios()) {
            if (!d.isUtilizavel()) {
                continue; // "R$ 0,00" para um diario que nem foi lido enganaria
            }
            String uf = Rotulos.uf(d.getMunicipio());
            total.putIfAbsent(uf, BigDecimal.ZERO);
            municipios.computeIfAbsent(uf, k -> new TreeSet<>()).add(Rotulos.municipio(d.getMunicipio()));
        }
        for (Contrato k : acervo.visao().getPainel().getContratos()) {
            total.merge(Rotulos.uf(k.getMunicipio()), k.getValor(), BigDecimal::add);
        }
        BigDecimal maior = Collections.max(total.values());
        List<String> ordem = new ArrayList<>(total.keySet());
        ordem.sort((a, b) -> total.get(b).compareTo(total.get(a)));
        barrasDeEstado.getChildren().clear();
        for (String uf : ordem) {
            String nomes = String.join(", ", municipios.get(uf));
            barrasDeEstado.getChildren().add(Estilo.barra(Rotulos.estado(uf) + " (" + uf + ")",
                    Contrato.formatarReal(total.get(uf)), maior.signum() == 0 ? 0 : total.get(uf).doubleValue() / maior.doubleValue(),
                    "Municípios: " + nomes, () -> navegador.filtrarEstado(uf)));
        }
    }

    /** Honestidade sempre visivel: leitura automatica erra, e nem todo diario pode ser lido. */
    private void mostrarAvisoDeLeitura(Cobertura c) {
        String frase = "Os dados são lidos automaticamente e podem ter erros. Antes de citar um número, "
                + "confira o trecho do diário na tela de Contratos.";
        if (c.getRecusados() > 0) {
            frase += " " + Rotulos.plural(c.getRecusados(), "diário não pôde ser lido",
                    "diários não puderam ser lidos") + " (PDF escaneado).";
        }
        avisoDeLeitura.setText(frase);
    }

    private void mostrarMaioresEmpresas() {
        List<Fornecedor> ranking = acervo.visao().getPainel().ranking();
        double maior = ranking.get(0).getTotal().doubleValue(); // so para o tamanho das barras
        barrasDeEmpresa.getChildren().clear();
        for (int i = 0; i < Math.min(MAIORES, ranking.size()); i++) {
            Fornecedor f = ranking.get(i);
            barrasDeEmpresa.getChildren().add(Estilo.barra(acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()),
                    f.getTotalFormatado(), f.getTotal().doubleValue() / maior,
                    "CNPJ " + f.getCnpj() + " · clique para ver a empresa",
                    () -> navegador.abrirEmpresas(f.getCnpj())));
        }
        totalDoPeriodo.setText("Total do período: " + Contrato.formatarReal(acervo.visao().getPainel().total()));
        maiorContrato = acervo.visao().getPainel().getContratos().get(0);
        for (Contrato k : acervo.visao().getPainel().getContratos()) {
            if (k.getValor().compareTo(maiorContrato.getValor()) > 0) {
                maiorContrato = k;
            }
        }
    }

    /** O tipo vai escrito na etiqueta: a cor ajuda, mas nao e o unico sinal. */
    private static Node cartaoDoAchado(Achado a) {
        Label etiqueta;
        String borda;
        if (Achado.ATENCAO.equals(a.getNivel())) {
            etiqueta = Estilo.chip("Vale olhar", "aviso");
            borda = "borda-aviso";
        } else if (Achado.LIMITE.equals(a.getNivel())) {
            etiqueta = Estilo.chip("Limite da leitura", "neutro");
            borda = "borda-neutra";
        } else {
            etiqueta = Estilo.chip("Para entender", "ok");
            borda = "borda-ok";
        }
        HBox topo = new HBox(10, etiqueta, Estilo.titulo(a.getTitulo()));
        topo.setAlignment(Pos.CENTER_LEFT);
        VBox cartao = Estilo.cartao(topo, Estilo.texto(a.getFrase()), Estilo.discreto(a.getEvidencia()));
        cartao.getStyleClass().add(borda);
        return cartao;
    }

    @FXML
    private void verContratos() {
        navegador.abrirContratos(null);
    }

    @FXML
    private void verMaiorContrato() {
        navegador.abrirContratos(maiorContrato);
    }

    @FXML
    private void verEmpresas() {
        navegador.abrirEmpresas(null);
    }

    @FXML
    private void verAtos() {
        navegador.abrirAtos(null);
    }

    @FXML
    private void buscarDiarios() {
        navegador.abrirColeta(acervo.uf());
    }

    @FXML
    private void limparFiltros() {
        navegador.limparFiltros();
    }
}
