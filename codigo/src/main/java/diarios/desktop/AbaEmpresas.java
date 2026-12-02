package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.analise.SinaisDaEmpresa;
import diarios.empresas.Cnpj;
import diarios.empresas.Empresa;
import diarios.empresas.ServicoEmpresas;
import diarios.extratores.Extrator;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Empresas contratadas a esquerda; a ficha (Receita Federal, via BrasilAPI), os contratos e
 * os sinais de atencao a direita. A consulta so acontece quando o usuario clica, e a resposta
 * fica guardada no banco: da segunda vez nao usa a rede.
 */
public class AbaEmpresas implements Aba {

    private static final String TITULO = "Empresas";

    private final Aplicacao app;
    private final ServicoEmpresas servico;
    private final Acervo acervo;
    private final Navegador navegador;
    private final ObservableList<Linha> todas = FXCollections.observableArrayList();
    private final FilteredList<Linha> filtradas = new FilteredList<>(todas, l -> true);
    private final TableView<Linha> tabela = new TableView<>();
    private final TextField busca = Estilo.busca("Buscar por nome ou CNPJ");
    private final CheckBox soComAlerta = new CheckBox("Só com sinais de atenção");
    private final Button consultarTodas;
    private final ProgressBar progresso = new ProgressBar(0);
    private final Label andamento = new Label();
    private final VBox ficha = new VBox(14);
    private final Node conteudo;

    AbaEmpresas(Aplicacao app, ServicoEmpresas servico, Acervo acervo, Navegador navegador) {
        this.app = app;
        this.servico = servico;
        this.acervo = acervo;
        this.navegador = navegador;

        consultarTodas = Estilo.botao("Consultar todas na Receita", this::consultarTodasAsEmpresas);
        Estilo.dica(consultarTodas, "Busca na BrasilAPI os dados públicos de cada empresa ainda não consultada.");
        Estilo.aoDigitar(busca, this::filtrar);
        soComAlerta.selectedProperty().addListener((o, a, b) -> filtrar());
        progresso.setPrefWidth(120);
        progresso.setVisible(false);
        progresso.managedProperty().bind(progresso.visibleProperty());

        FlowPane acoes = new FlowPane(12, 8, soComAlerta, consultarTodas);
        acoes.setRowValignment(javafx.geometry.VPos.CENTER);
        HBox situacao = new HBox(10, progresso, andamento);
        situacao.visibleProperty().bind(andamento.textProperty().isNotEmpty());
        situacao.managedProperty().bind(situacao.visibleProperty());
        andamento.getStyleClass().add("sub");
        VBox barra = new VBox(8, new HBox(busca), acoes, situacao);
        barra.setPadding(new Insets(12));

        montarTabela();
        VBox.setVgrow(tabela, Priority.ALWAYS);
        VBox esquerda = new VBox(barra, tabela);

        ficha.setPadding(new Insets(18));
        ScrollPane rolagem = new ScrollPane(ficha);
        rolagem.setFitToWidth(true);

        SplitPane divisao = new SplitPane(esquerda, rolagem);
        divisao.setDividerPositions(0.55);
        conteudo = divisao;
        mostrar(null);
    }

    private void montarTabela() {
        Tabelas.preparar(tabela, Estilo.vazio("Nenhuma empresa encontrada",
                "Mude a busca ou desmarque o filtro de sinais.", Estilo.botao("Limpar filtros", this::limparFiltros)));
        TableColumn<Linha, String> nome = Tabelas.duasLinhas("Empresa", 260, l -> l.nome,
                l -> "CNPJ " + l.fornecedor.getCnpj()
                        + (Cnpj.valido(l.fornecedor.getCnpj()) ? "" : " · número inválido"));
        TableColumn<Linha, Double> total = Tabelas.reais("Total contratado", 140, l -> l.fornecedor.getTotal());
        TableColumn<Linha, Integer> sinais = new TableColumn<>("Sinais");
        sinais.setMinWidth(90);
        sinais.setMaxWidth(110);
        sinais.setCellValueFactory(v -> new javafx.beans.property.SimpleObjectProperty<>(v.getValue().sinais));
        sinais.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Integer item, boolean vazio) {
                super.updateItem(item, vazio);
                setAlignment(Pos.CENTER);
                if (vazio || item == null || item == 0) {
                    setText(vazio ? null : "–");
                    setGraphic(null);
                    return;
                }
                setText(null);
                setGraphic(Estilo.chip(Rotulos.plural(item, "sinal", "sinais"), "aviso"));
            }
        });
        tabela.getColumns().addAll(java.util.List.of(nome, total, sinais));
        SortedList<Linha> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenadas);
        total.setSortType(TableColumn.SortType.DESCENDING);
        tabela.getSortOrder().add(total);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, antes, agora) ->
                mostrar(agora == null ? null : agora.fornecedor));
    }

    @Override
    public String getTitulo() {
        return TITULO;
    }

    @Override
    public String getDescricao() {
        return "Quem recebeu contratos, quanto somou, e o que vale a pena olhar com atenção.";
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
        Linha atual = tabela.getSelectionModel().getSelectedItem();
        String cnpj = atual == null ? null : atual.fornecedor.getCnpj();
        recarregarLinhas();
        if (cnpj != null) {
            marcar(cnpj);
        }
        if (tabela.getSelectionModel().getSelectedItem() == null && !tabela.getItems().isEmpty()) {
            tabela.getSelectionModel().select(0);
        }
    }

    void esquecerFichas() {
        acervo.esquecerFichas();
    }

    /** Vindo de outra tela: limpa os filtros para a empresa aparecer e a seleciona. */
    void selecionar(String cnpj) {
        limparFiltros();
        marcar(cnpj);
    }

    private void marcar(String cnpj) {
        for (Linha l : tabela.getItems()) {
            if (l.fornecedor.getCnpj().equals(cnpj)) {
                tabela.getSelectionModel().select(l);
                tabela.scrollTo(l);
                return;
            }
        }
    }

    private void limparFiltros() {
        busca.clear();
        soComAlerta.setSelected(false);
    }

    private void filtrar() {
        String palavra = Extrator.semAcento(busca.getText().trim().toLowerCase());
        String digitos = Cnpj.somenteDigitos(palavra);
        filtradas.setPredicate(l -> (!soComAlerta.isSelected() || l.sinais > 0)
                && (palavra.isEmpty() || Extrator.semAcento(l.nome.toLowerCase()).contains(palavra)
                    || (digitos.length() >= 4 && Cnpj.somenteDigitos(l.fornecedor.getCnpj()).contains(digitos))));
    }

    /** Refaz a tabela; a coluna Sinais usa a ficha em cache quando ela existe. */
    private void recarregarLinhas() {
        ArrayList<Linha> linhas = new ArrayList<>();
        SinaisDaEmpresa regras = new SinaisDaEmpresa();
        int faltam = 0;
        for (Fornecedor f : acervo.visao().getPainel().ranking()) {
            Empresa ficha = acervo.ficha(f.getCnpj());
            linhas.add(new Linha(f, acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()),
                    regras.avaliar(f, ficha).size()));
            if (ficha == null && Cnpj.valido(f.getCnpj())) {
                faltam++;
            }
        }
        todas.setAll(linhas);
        tabela.sort();
        consultarTodas.setText(faltam == 0 ? "Todas já consultadas" : "Consultar todas (" + faltam + ") na Receita");
        consultarTodas.setDisable(faltam == 0);
    }

    /** Consulta uma por vez (o cliente ja espera 1 s entre chamadas) e mostra o andamento. */
    private void consultarTodasAsEmpresas() {
        ArrayList<Fornecedor> alvo = new ArrayList<>();
        acervo.esquecerFichas();
        for (Linha l : todas) {
            if (Cnpj.valido(l.fornecedor.getCnpj()) && acervo.ficha(l.fornecedor.getCnpj()) == null) {
                alvo.add(l.fornecedor);
            }
        }
        consultarTodas.setDisable(true);
        progresso.setVisible(true);
        Task<Integer> tarefa = new Task<>() {
            @Override
            protected Integer call() {
                int falhas = 0;
                for (int i = 0; i < alvo.size(); i++) {
                    updateMessage("Consultando " + (i + 1) + " de " + alvo.size() + "…");
                    updateProgress(i, alvo.size());
                    try {
                        servico.buscar(alvo.get(i).getCnpj());
                    } catch (Exception e) {
                        falhas++;
                    }
                }
                updateProgress(alvo.size(), alvo.size());
                return falhas;
            }
        };
        progresso.progressProperty().bind(tarefa.progressProperty());
        andamento.textProperty().bind(tarefa.messageProperty());
        tarefa.setOnSucceeded(e -> {
            terminarConsulta(tarefa.getValue() == 0 ? "Consulta concluída."
                    : "Concluída, mas " + tarefa.getValue() + " não responderam. Tente de novo mais tarde.");
        });
        tarefa.setOnFailed(e -> terminarConsulta("Não foi possível consultar. Verifique a internet."));
        Thread t = new Thread(tarefa, "consulta-todas");
        t.setDaemon(true);
        t.start();
    }

    private void terminarConsulta(String mensagem) {
        progresso.progressProperty().unbind();
        andamento.textProperty().unbind();
        progresso.setVisible(false);
        andamento.setText(mensagem);
        acervo.esquecerFichas();
        atualizar();
    }

    /** Uma linha da tabela: o fornecedor, o nome exibido e quantos sinais ele tem hoje. */
    private static final class Linha {
        final Fornecedor fornecedor;
        final String nome;
        final int sinais;

        Linha(Fornecedor fornecedor, String nome, int sinais) {
            this.fornecedor = fornecedor;
            this.nome = nome;
            this.sinais = sinais;
        }
    }

    // ---------- ficha

    private void mostrar(Fornecedor f) {
        ficha.getChildren().clear();
        if (f == null) {
            ficha.getChildren().add(Estilo.vazio("Escolha uma empresa",
                    "A ficha, os contratos e os sinais de atenção aparecem aqui.", null));
            return;
        }
        desenhar(f, "");
    }

    private void desenhar(Fornecedor f, String aviso) {
        ficha.getChildren().clear();
        Empresa empresa = acervo.ficha(f.getCnpj());

        Label nome = Estilo.texto(acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()));
        nome.getStyleClass().add("title-4");
        Label valor = new Label(f.getTotalFormatado());
        valor.getStyleClass().add("valor-grande");
        Label resumo = Estilo.discreto("em " + Rotulos.plural(f.getContratos(), "contratação", "contratações")
                + " desde " + Rotulos.data(f.getPrimeiraData()));

        FlowPane chips = new FlowPane(8, 8);
        chips.getChildren().add(Cnpj.valido(f.getCnpj())
                ? Estilo.chip("CNPJ " + f.getCnpj(), "neutro") : Estilo.chip("CNPJ inválido: " + f.getCnpj(), "ruim"));
        if (empresa != null && !empresa.getSituacao().isEmpty()) {
            chips.getChildren().add(Estilo.chip("Empresa " + empresa.getSituacao().toLowerCase(),
                    empresa.isAtiva() ? "ok" : "ruim"));
        }
        ficha.getChildren().addAll(nome, valor, resumo, chips);

        if (!aviso.isEmpty()) {
            VBox erro = Estilo.cartao(Estilo.texto(aviso));
            erro.getStyleClass().add("borda-ruim");
            ficha.getChildren().add(erro);
        }
        ficha.getChildren().add(empresa == null ? convite(f) : dadosDaReceita(empresa));
        ficha.getChildren().addAll(sinais(f, empresa), contratos(f));
    }

    /** Sem ficha ainda: explica o que a consulta traz antes de pedir o clique. */
    private Node convite(Fornecedor f) {
        if (!Cnpj.valido(f.getCnpj())) {
            return Estilo.cartao(Estilo.titulo("Dados da Receita Federal"), Estilo.discreto(
                    "Este CNPJ tem os dígitos errados no diário, então não dá para consultá-lo."));
        }
        Button consultar = Estilo.botaoPrincipal("Consultar na Receita", () -> { });
        consultar.setOnAction(e -> consultar(f, consultar));
        return Estilo.cartao(Estilo.titulo("Dados da Receita Federal"),
                Estilo.discreto("Nome oficial, situação, data de abertura, atividade e capital social. "
                        + "Usa a internet uma única vez."),
                consultar);
    }

    private void consultar(Fornecedor f, Button botao) {
        botao.setDisable(true);
        botao.setText("Consultando…");
        Task<Empresa> tarefa = new Task<>() {
            @Override
            protected Empresa call() throws Exception {
                return servico.buscar(f.getCnpj());
            }
        };
        tarefa.setOnSucceeded(e -> {
            acervo.esquecerFichas();
            atualizar();
        });
        tarefa.setOnFailed(e -> {
            Linha l = tabela.getSelectionModel().getSelectedItem();
            if (l != null && l.fornecedor == f) {
                desenhar(f, "Não foi possível consultar. Verifique a internet e tente de novo. Detalhe: "
                        + tarefa.getException().getMessage());
            }
        });
        Thread t = new Thread(tarefa, "consulta-cnpj");
        t.setDaemon(true);
        t.start();
    }

    private Node dadosDaReceita(Empresa e) {
        GridPane grade = new GridPane();
        grade.setHgap(16);
        grade.setVgap(6);
        int linha = 0;
        linha = linhaDaFicha(grade, linha, "Nome fantasia", e.getNomeFantasia());
        linha = linhaDaFicha(grade, linha, "Aberta em", abertura(e));
        linha = linhaDaFicha(grade, linha, "Atividade", e.getAtividade());
        linha = linhaDaFicha(grade, linha, "Porte", e.getPorte());
        linha = linhaDaFicha(grade, linha, "Município", (e.getMunicipio() + " " + e.getUf()).trim());
        linhaDaFicha(grade, linha, "Capital social", e.getCapitalSocial() > 0
                ? Contrato.formatarReal(e.getCapitalSocial()) : "");
        return Estilo.cartao(Estilo.titulo("Dados da Receita Federal"), grade,
                Estilo.discreto("Fonte: BrasilAPI. Mostra a situação de hoje, não a da data do contrato."));
    }

    private static String abertura(Empresa e) {
        long meses = e.mesesDeAtividade(LocalDate.now());
        if (meses < 0) {
            return e.getInicioAtividade();
        }
        String data = LocalDate.parse(e.getInicioAtividade()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        long anos = meses / 12;
        long resto = meses % 12;
        return data + "  (" + anos + (anos == 1 ? " ano" : " anos") + " e " + resto
                + (resto == 1 ? " mês" : " meses") + ")";
    }

    private static int linhaDaFicha(GridPane grade, int linha, String rotulo, String valor) {
        if (valor == null || valor.isBlank()) {
            return linha;
        }
        Label r = new Label(rotulo);
        r.getStyleClass().add("ficha-rotulo");
        r.setMinWidth(Region.USE_PREF_SIZE); // sem isso o valor longo espreme o rótulo em "..."
        Label v = new Label(valor);
        v.getStyleClass().add("ficha-valor");
        v.setWrapText(true);
        grade.add(r, 0, linha);
        grade.add(v, 1, linha);
        GridPane.setHgrow(v, Priority.ALWAYS);
        return linha + 1;
    }

    private Node sinais(Fornecedor f, Empresa empresa) {
        VBox caixa = new VBox(8, Estilo.titulo("Sinais de atenção"),
                Estilo.discreto("Sinal não é acusação: é um lugar onde vale olhar. Cada um diz o que não prova."));
        java.util.List<Achado> lista = new SinaisDaEmpresa().avaliar(f, empresa);
        if (lista.isEmpty()) {
            caixa.getChildren().add(Estilo.texto("Nenhum sinal pelas regras atuais."
                    + (empresa == null ? " Consulte a Receita para aplicar todas as regras." : "")));
        }
        for (Achado a : lista) {
            VBox cartao = Estilo.cartao(Estilo.titulo(a.getTitulo()), Estilo.texto(a.getFrase()),
                    Estilo.discreto(a.getEvidencia()));
            cartao.getStyleClass().add(Achado.ATENCAO.equals(a.getNivel()) ? "borda-aviso" : "borda-ok");
            caixa.getChildren().add(cartao);
        }
        return caixa;
    }

    private Node contratos(Fornecedor f) {
        VBox caixa = Estilo.cartao(Estilo.titulo("Contratos desta empresa"));
        for (Contrato c : acervo.visao().getPainel().getContratos()) {
            if (!c.getCnpj().equals(f.getCnpj())) {
                continue;
            }
            Hyperlink link = new Hyperlink(Rotulos.data(c.getData()) + "  ·  " + Rotulos.municipio(c.getMunicipio())
                    + "  ·  " + Contrato.formatarReal(c.getValor()) + "  →");
            link.setOnAction(e -> navegador.abrirContratos(c));
            caixa.getChildren().add(link);
        }
        return caixa;
    }
}
