package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Assunto;
import diarios.analise.Rotulos;
import diarios.etapas.Privacidade;
import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Todos os atos, com busca e filtros, e o detalhe do ato escolhido: resumo primeiro, texto depois. */
public class AbaAtos implements Aba {

    private static final String TITULO = "Atos publicados";
    private static final String TODOS_ASSUNTOS = "Todos os assuntos";
    private static final String TODAS_SITUACOES = "Qualquer situação";

    private final Aplicacao app;
    private final Acervo acervo;
    private final ObservableList<Ato> todos = FXCollections.observableArrayList();
    private final FilteredList<Ato> filtrados = new FilteredList<>(todos, a -> true);
    private final TableView<Ato> tabela = new TableView<>();
    private final TextField busca = Estilo.busca("Buscar uma palavra no título ou no texto");
    private final ComboBox<String> assunto = new ComboBox<>();
    private final ComboBox<String> situacao = new ComboBox<>();
    private final Label contagem = new Label();
    private final VBox detalhe = new VBox(12);
    private final Node conteudo;

    AbaAtos(Aplicacao app, Acervo acervo) {
        this.app = app;
        this.acervo = acervo;

        assunto.setItems(FXCollections.observableArrayList(TODOS_ASSUNTOS,
                Rotulos.assunto(Assunto.CONTRATACAO), Rotulos.assunto(Assunto.LICITACAO),
                Rotulos.assunto(Assunto.PESSOAL), Rotulos.assunto(Assunto.NORMA),
                Rotulos.assunto(Assunto.ORCAMENTO), Rotulos.assunto(Assunto.NOTIFICACAO),
                Rotulos.assunto(Assunto.OUTRO)));
        situacao.setItems(FXCollections.observableArrayList(TODAS_SITUACOES,
                Rotulos.situacao(Decisao.ACEITO), Rotulos.situacao(Decisao.DUVIDOSO),
                Rotulos.situacao(Decisao.REJEITADO)));
        limparFiltros();
        Estilo.aoDigitar(busca, this::filtrar);
        assunto.valueProperty().addListener((o, a, b) -> filtrar());
        situacao.valueProperty().addListener((o, a, b) -> filtrar());

        HBox linhaBusca = new HBox(8, busca);
        FlowPane filtros = new FlowPane(8, 8, assunto, situacao,
                Estilo.botao("Limpar", this::limparFiltros));
        contagem.getStyleClass().add("sub");
        VBox barra = new VBox(8, linhaBusca, filtros, contagem);
        barra.setPadding(new Insets(12));

        montarTabela();
        VBox.setVgrow(tabela, Priority.ALWAYS);
        VBox esquerda = new VBox(barra, tabela);

        detalhe.setPadding(new Insets(18));
        ScrollPane rolagem = new ScrollPane(detalhe);
        rolagem.setFitToWidth(true);
        mostrar(null);

        SplitPane divisao = new SplitPane(esquerda, rolagem);
        divisao.setDividerPositions(0.6);
        conteudo = divisao;
    }

    private void montarTabela() {
        Tabelas.preparar(tabela, Estilo.vazio("Nenhum ato encontrado",
                "Tente outra palavra ou limpe os filtros.", Estilo.botao("Limpar filtros", this::limparFiltros)));
        TableColumn<Ato, String> titulo = Tabelas.duasLinhas("Publicação", 300,
                a -> a.getTitulo(),
                a -> Rotulos.municipio(a.getMunicipio()) + " · " + Rotulos.data(a.getDataDiario()));
        TableColumn<Ato, String> sobre = Tabelas.texto("Assunto", 105, a -> Rotulos.assunto(Assunto.de(a)));
        sobre.setMinWidth(100);
        sobre.setMaxWidth(120);
        TableColumn<Ato, String> leitura = Tabelas.texto("Situação", 105, a -> a.getDecisao().name());
        leitura.setMinWidth(105);
        leitura.setMaxWidth(120);
        leitura.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean vazio) {
                super.updateItem(item, vazio);
                setGraphic(vazio || item == null ? null : Estilo.chipDaSituacao(Decisao.valueOf(item)));
            }
        });
        tabela.getColumns().addAll(List.of(titulo, sobre, leitura));
        // a publicacao e o que se le primeiro e fica com toda a largura que sobrar
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        SortedList<Ato> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenados);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> mostrar(b));
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Cada publicação do diário, com um resumo em frase simples e o texto original.";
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
        ArrayList<Ato> lista = new ArrayList<>();
        for (Diario d : acervo.visao().getDiarios()) {
            lista.addAll(d.getAtos());
        }
        todos.setAll(lista);
        filtrar();
        if (tabela.getSelectionModel().getSelectedItem() == null && !tabela.getItems().isEmpty()) {
            tabela.getSelectionModel().select(0);
        }
    }

    /** Vindo de outra tela: limpa os filtros para o ato aparecer e o seleciona. */
    void selecionar(String identidade) {
        limparFiltros();
        Ato a = acervo.ato(identidade);
        if (a != null) {
            tabela.getSelectionModel().select(a);
            tabela.scrollTo(a);
            mostrar(a);
        }
    }

    private void limparFiltros() {
        busca.clear();
        assunto.setValue(TODOS_ASSUNTOS);
        situacao.setValue(TODAS_SITUACOES);
        filtrar(); // na hora: quem chamou vai procurar o ato na lista
    }

    private void filtrar() {
        String[] palavras = Extrator.semAcento(busca.getText().trim().toLowerCase()).split("\\s+");
        String sobre = assunto.getValue();
        String leitura = situacao.getValue();
        filtrados.setPredicate(a ->
                (sobre == null || TODOS_ASSUNTOS.equals(sobre) || sobre.equals(Rotulos.assunto(Assunto.de(a))))
                && (leitura == null || TODAS_SITUACOES.equals(leitura)
                    || leitura.equals(Rotulos.situacao(a.getDecisao())))
                && temTodas(a, palavras));
        contagem.setText("Mostrando " + filtrados.size() + " de " + Rotulos.plural(todos.size(), "ato", "atos"));
    }

    /** Sem diferenca de acento ou maiuscula, e com todas as palavras digitadas, em qualquer ordem. */
    private static boolean temTodas(Ato a, String[] palavras) {
        for (String p : palavras) {
            if (!p.isEmpty() && !a.getTextoDeBusca().contains(p)) {
                return false;
            }
        }
        return true;
    }

    private void mostrar(Ato a) {
        detalhe.getChildren().clear();
        if (a == null) {
            detalhe.getChildren().add(Estilo.vazio("Escolha uma publicação",
                    "O resumo, os dados encontrados e o texto original aparecem aqui.", null));
            return;
        }
        Label titulo = Estilo.texto(Privacidade.mascararCpf(a.getTitulo()));
        titulo.getStyleClass().add("title-4");

        FlowPane chips = new FlowPane(8, 8,
                Estilo.chipDaSituacao(a.getDecisao()),
                Estilo.chip(Rotulos.tipoDeAto(a.getEspecie()), "neutro"),
                Estilo.chip(Rotulos.assunto(Assunto.de(a)), "neutro"));

        Diario dono = acervo.diarioDe(a);
        detalhe.getChildren().addAll(titulo, chips,
                Estilo.cartao(Estilo.titulo("Em resumo"),
                        Estilo.texto(app.leitor().ler(a, a.getDataDiario()))),
                textoDoAto(a),
                dados(a, dono),
                criterio(a));
    }

    private static Node textoDoAto(Ato a) {
        TextArea texto = new TextArea(Privacidade.mascararCpf(a.getTexto()));
        texto.setEditable(false);
        texto.setWrapText(true);
        texto.setPrefRowCount(12);
        return Estilo.cartao(Estilo.titulo("Texto original"), texto);
    }

    /** Os dados agrupados por tipo, cada um com o trecho de onde saiu: a prova de que nao foi inventado. */
    private static Node dados(Ato a, Diario dono) {
        VBox caixa = new VBox(8);
        for (TipoFato tipo : TipoFato.values()) {
            ArrayList<Fato> fatos = a.getFatosDoTipo(tipo);
            if (fatos.isEmpty()) {
                continue;
            }
            VBox lista = new VBox(8);
            for (Fato f : fatos) {
                String valor = tipo == TipoFato.REFERENCIA ? Rotulos.norma(f.getValor()) : f.getValor();
                Label v = Estilo.texto(valor);
                v.getStyleClass().add("ficha-valor");
                lista.getChildren().add(v);
                if (dono != null) {
                    lista.getChildren().add(Estilo.discreto("…"
                            + Privacidade.mascararCpf(f.provar(dono.getTextoLimpo(), 60)) + "…"));
                }
            }
            TitledPane grupo = new TitledPane(Rotulos.tipoDeFato(tipo) + " (" + fatos.size() + ")", lista);
            grupo.setExpanded(tipo == TipoFato.VALOR || tipo == TipoFato.CNPJ);
            grupo.setAnimated(false);
            caixa.getChildren().add(grupo);
        }
        if (caixa.getChildren().isEmpty()) {
            caixa.getChildren().add(Estilo.discreto("Nenhum dado encontrado neste ato."));
        }
        return Estilo.cartao(Estilo.titulo("Dados encontrados"), caixa);
    }

    private static Node criterio(Ato a) {
        return Estilo.cartao(Estilo.titulo("Por que \"" + Rotulos.situacao(a.getDecisao()) + "\"?"),
                Estilo.texto(Rotulos.explicacao(a.getDecisao())),
                Estilo.discreto("Neste ato: " + a.getMotivo() + "."));
    }
}
