package diarios.desktop.controller;

import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.analise.SinaisDaEmpresa;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.desktop.Tabelas;
import diarios.empresas.Cnpj;
import diarios.empresas.Empresa;
import diarios.empresas.ServicoEmpresas;
import diarios.extratores.Extrator;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller da tela Empresas. A consulta a Receita (BrasilAPI) so acontece quando a pessoa
 * clica, e a resposta fica guardada no banco: da segunda vez nao usa a rede.
 */
public class EmpresasController implements Aba {

    @FXML private SplitPane raiz;
    @FXML private TextField busca;
    @FXML private CheckBox soComAlerta;
    @FXML private Button consultarTodas;
    @FXML private HBox situacao;
    @FXML private ProgressBar progresso;
    @FXML private Label andamento;
    @FXML private TableView<Linha> tabela;
    @FXML private TableColumn<Linha, String> colunaEmpresa;
    @FXML private TableColumn<Linha, BigDecimal> colunaTotal;
    @FXML private TableColumn<Linha, Integer> colunaSinais;
    @FXML private VBox nadaEscolhido;
    @FXML private VBox ficha;
    @FXML private Label nome;
    @FXML private Label valor;
    @FXML private Label resumo;
    @FXML private FlowPane etiquetas;
    @FXML private VBox erro;
    @FXML private Label textoDoErro;
    @FXML private VBox convite;
    @FXML private Label textoDoConvite;
    @FXML private Button botaoConsultar;
    @FXML private VBox dadosDaReceita;
    @FXML private GridPane grade;
    @FXML private VBox listaDeSinais;
    @FXML private VBox contratosDaEmpresa;

    private final ObservableList<Linha> todas = FXCollections.observableArrayList();
    private final FilteredList<Linha> filtradas = new FilteredList<>(todas, l -> true);
    private ServicoEmpresas servico;
    private Acervo acervo;
    private Navegador navegador;

    @FXML
    private void initialize() {
        montarTabela();
        Estilo.aoDigitar(busca, this::filtrar);
        soComAlerta.selectedProperty().addListener((o, antes, agora) -> filtrar());

        // a linha de andamento so aparece quando ha o que dizer
        situacao.visibleProperty().bind(andamento.textProperty().isNotEmpty());
        for (Node parte : List.of(situacao, progresso, nadaEscolhido, ficha, erro, convite, botaoConsultar,
                dadosDaReceita)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
        mostrar(null);
    }

    public void iniciar(ServicoEmpresas servico, Acervo acervo, Navegador navegador) {
        this.servico = servico;
        this.acervo = acervo;
        this.navegador = navegador;
    }

    private void montarTabela() {
        Tabelas.ligarDuasLinhas(colunaEmpresa, l -> l.nome,
                l -> "CNPJ " + l.fornecedor.getCnpj()
                        + (Cnpj.valido(l.fornecedor.getCnpj()) ? "" : " · número inválido"));
        Tabelas.ligarReais(colunaTotal, l -> l.fornecedor.getTotal());
        colunaSinais.setCellValueFactory(v -> new SimpleObjectProperty<>(v.getValue().sinais));
        colunaSinais.setCellFactory(c -> new TableCell<>() {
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
        SortedList<Linha> ordenadas = new SortedList<>(filtradas);
        ordenadas.comparatorProperty().bind(tabela.comparatorProperty());
        tabela.setItems(ordenadas);
        tabela.getSortOrder().add(colunaTotal);
        tabela.getSelectionModel().selectedItemProperty().addListener((o, antes, agora) ->
                mostrar(agora == null ? null : agora.fornecedor));
    }

    @Override
    public String getTitulo() {
        return "Empresas";
    }

    @Override
    public String getDescricao() {
        return "Quem recebeu contratos, quanto somou, e o que vale a pena olhar com atenção.";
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

    public void esquecerFichas() {
        acervo.esquecerFichas();
    }

    /** Vindo de outra tela: limpa os filtros para a empresa aparecer e a seleciona. */
    public void selecionar(String cnpj) {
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

    @FXML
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
        List<Linha> linhas = new ArrayList<>();
        SinaisDaEmpresa regras = new SinaisDaEmpresa();
        int faltam = 0;
        for (Fornecedor f : acervo.visao().getPainel().ranking()) {
            Empresa empresa = acervo.ficha(f.getCnpj());
            linhas.add(new Linha(f, acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()),
                    regras.avaliar(f, empresa).size()));
            if (empresa == null && Cnpj.valido(f.getCnpj())) {
                faltam++;
            }
        }
        todas.setAll(linhas);
        tabela.sort();
        consultarTodas.setText(faltam == 0 ? "Todas já consultadas" : "Consultar todas (" + faltam + ") na Receita");
        consultarTodas.setDisable(faltam == 0);
    }

    /** Consulta uma por vez (o cliente ja espera 1 s entre chamadas) e mostra o andamento. */
    @FXML
    private void consultarTodasAsEmpresas() {
        List<Fornecedor> alvo = new ArrayList<>();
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
        tarefa.setOnSucceeded(e -> terminarConsulta(tarefa.getValue() == 0 ? "Consulta concluída."
                : "Concluída, mas " + tarefa.getValue() + " não responderam. Tente de novo mais tarde."));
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

    // ---------- ficha

    private void mostrar(Fornecedor f) {
        nadaEscolhido.setVisible(f == null);
        ficha.setVisible(f != null);
        if (f != null) {
            desenhar(f, "");
        }
    }

    private void desenhar(Fornecedor f, String aviso) {
        Empresa empresa = acervo.ficha(f.getCnpj());
        nome.setText(acervo.nomeDaEmpresa(f.getCnpj(), f.getNome()));
        valor.setText(f.getTotalFormatado());
        resumo.setText("em " + Rotulos.plural(f.getContratos(), "contratação", "contratações")
                + " desde " + Rotulos.data(f.getPrimeiraData()));

        etiquetas.getChildren().setAll(Cnpj.valido(f.getCnpj())
                ? Estilo.chip("CNPJ " + f.getCnpj(), "neutro") : Estilo.chip("CNPJ inválido: " + f.getCnpj(), "ruim"));
        if (empresa != null && !empresa.getSituacao().isEmpty()) {
            etiquetas.getChildren().add(Estilo.chip("Empresa " + empresa.getSituacao().toLowerCase(),
                    empresa.isAtiva() ? "ok" : "ruim"));
        }

        erro.setVisible(!aviso.isEmpty());
        textoDoErro.setText(aviso);
        convite.setVisible(empresa == null);
        dadosDaReceita.setVisible(empresa != null);
        if (empresa == null) {
            mostrarConvite(f);
        } else {
            mostrarDadosDaReceita(empresa);
        }
        mostrarSinais(f, empresa);
        mostrarContratos(f);
    }

    /** Sem ficha ainda: explica o que a consulta traz antes de pedir o clique. */
    private void mostrarConvite(Fornecedor f) {
        boolean valido = Cnpj.valido(f.getCnpj());
        textoDoConvite.setText(valido
                ? "Nome oficial, situação, data de abertura, atividade e capital social. Usa a internet uma única vez."
                : "Este CNPJ tem os dígitos errados no diário, então não dá para consultá-lo.");
        botaoConsultar.setVisible(valido);
        botaoConsultar.setDisable(false);
        botaoConsultar.setText("Consultar na Receita");
    }

    @FXML
    private void consultarNaReceita() {
        Fornecedor f = tabela.getSelectionModel().getSelectedItem().fornecedor;
        botaoConsultar.setDisable(true);
        botaoConsultar.setText("Consultando…");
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

    private void mostrarDadosDaReceita(Empresa e) {
        grade.getChildren().clear();
        int linha = 0;
        linha = linhaDaFicha(linha, "Nome fantasia", e.getNomeFantasia());
        linha = linhaDaFicha(linha, "Aberta em", abertura(e));
        linha = linhaDaFicha(linha, "Atividade", e.getAtividade());
        linha = linhaDaFicha(linha, "Porte", e.getPorte());
        linha = linhaDaFicha(linha, "Município", (e.getMunicipio() + " " + e.getUf()).trim());
        linhaDaFicha(linha, "Capital social", e.getCapitalSocial().signum() > 0
                ? Contrato.formatarReal(e.getCapitalSocial()) : "");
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

    private int linhaDaFicha(int linha, String rotulo, String texto) {
        if (texto == null || texto.isBlank()) {
            return linha;
        }
        Label r = new Label(rotulo);
        r.getStyleClass().add("ficha-rotulo");
        r.setMinWidth(Region.USE_PREF_SIZE); // sem isso o valor longo espreme o rótulo em "..."
        Label v = new Label(texto);
        v.getStyleClass().add("ficha-valor");
        v.setWrapText(true);
        grade.add(r, 0, linha);
        grade.add(v, 1, linha);
        return linha + 1;
    }

    private void mostrarSinais(Fornecedor f, Empresa empresa) {
        listaDeSinais.getChildren().clear();
        List<Achado> lista = new SinaisDaEmpresa().avaliar(f, empresa);
        if (lista.isEmpty()) {
            listaDeSinais.getChildren().add(Estilo.texto("Nenhum sinal pelas regras atuais."
                    + (empresa == null ? " Consulte a Receita para aplicar todas as regras." : "")));
        }
        for (Achado a : lista) {
            VBox cartao = Estilo.cartao(Estilo.titulo(a.getTitulo()), Estilo.texto(a.getFrase()),
                    Estilo.discreto(a.getEvidencia()));
            cartao.getStyleClass().add(Achado.ATENCAO.equals(a.getNivel()) ? "borda-aviso" : "borda-ok");
            listaDeSinais.getChildren().add(cartao);
        }
    }

    private void mostrarContratos(Fornecedor f) {
        contratosDaEmpresa.getChildren().clear();
        for (Contrato c : acervo.visao().getPainel().getContratos()) {
            if (!c.getCnpj().equals(f.getCnpj())) {
                continue;
            }
            Hyperlink link = new Hyperlink(Rotulos.data(c.getData()) + "  ·  " + Rotulos.municipio(c.getMunicipio())
                    + "  ·  " + Contrato.formatarReal(c.getValor()) + "  →");
            link.setOnAction(e -> navegador.abrirContratos(c));
            contratosDaEmpresa.getChildren().add(link);
        }
    }

    /** Uma linha da tabela: o fornecedor, o nome exibido e quantos sinais ele tem hoje. */
    private static final class Linha {
        private final Fornecedor fornecedor;
        private final String nome;
        private final int sinais;

        private Linha(Fornecedor fornecedor, String nome, int sinais) {
            this.fornecedor = fornecedor;
            this.nome = nome;
            this.sinais = sinais;
        }
    }
}
