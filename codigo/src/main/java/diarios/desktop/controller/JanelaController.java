package diarios.desktop.controller;

import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.desktop.Aba;
import diarios.desktop.Acervo;
import diarios.desktop.Estilo;
import diarios.desktop.Navegador;
import diarios.empresas.ClienteBrasilApi;
import diarios.empresas.ServicoEmpresas;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.persistencia.Banco;
import diarios.servidor.Servidor;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;

public class JanelaController implements Navegador {

    private static final int PORTA_WEB = 8080;

    @FXML private ToggleGroup menu;
    @FXML private ToggleButton menuInicio;
    @FXML private ToggleButton menuContratos;
    @FXML private ToggleButton menuEmpresas;
    @FXML private ToggleButton menuAtos;
    @FXML private ToggleButton menuNormas;
    @FXML private ToggleButton menuGraficos;
    @FXML private ToggleButton menuColeta;
    @FXML private ToggleButton menuAjuda;
    @FXML private ToggleSwitch modoEscuro;
    @FXML private Label tituloDaPagina;
    @FXML private Label descricaoDaPagina;
    @FXML private ProgressIndicator girando;
    @FXML private Label status;
    @FXML private javafx.scene.layout.FlowPane filtros;
    @FXML private FiltrosController filtrosController;
    @FXML private StackPane area;

    private final List<Aba> abas = new ArrayList<>();
    private Aplicacao app;
    private Banco banco;
    private Consumer<String> abrirEndereco;
    private Acervo acervo;
    private Servidor servidorWeb;
    private ContratosController contratos;
    private EmpresasController empresas;
    private AtosController atos;
    private ColetaController coleta;
    private GraficosController graficos;
    private AjudaController ajuda;
    private Aba atual;
    private boolean carregado = false;
    private List<Diario> mostrados = null;

    @FXML
    private void initialize() {
        girando.managedProperty().bind(girando.visibleProperty());
        modoEscuro.selectedProperty().addListener((o, antes, escuro) -> Application.setUserAgentStylesheet(
                escuro ? new PrimerDark().getUserAgentStylesheet() : new PrimerLight().getUserAgentStylesheet()));
    }

    public void iniciar(Aplicacao app, Banco banco, Consumer<String> abrirEndereco) {
        this.app = app;
        this.banco = banco;
        this.abrirEndereco = abrirEndereco;
        ServicoEmpresas servico = new ServicoEmpresas(banco, new ClienteBrasilApi());
        acervo = new Acervo(app, servico);
        filtrosController.iniciar(app, acervo, this::atualizarTelas);
        montarTelas(servico);
        montarMenu();
        irPara(abas.get(0));
    }

    private void montarTelas(ServicoEmpresas servico) {
        InicioController inicio = carregar("inicio.fxml");
        inicio.iniciar(acervo, this);
        contratos = carregar("contratos.fxml");
        contratos.iniciar(acervo, this);
        empresas = carregar("empresas.fxml");
        empresas.iniciar(servico, acervo, this);
        atos = carregar("atos.fxml");
        atos.iniciar(app, acervo);
        NormasController normas = carregar("normas.fxml");
        normas.iniciar(acervo, this);
        graficos = carregar("graficos.fxml");
        graficos.iniciar(banco, acervo, this);
        coleta = carregar("coleta.fxml");
        coleta.iniciar(app, this::reprocessarSemLer);
        ajuda = carregar("ajuda.fxml");

        abas.addAll(List.of(inicio, contratos, empresas, atos, normas, graficos, coleta, ajuda));
    }

    private static <T> T carregar(String arquivo) {
        FXMLLoader leitor = new FXMLLoader(JanelaController.class.getResource("/diarios/fxml/" + arquivo));
        try {
            leitor.load();
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui montar a tela " + arquivo, e);
        }
        return leitor.getController();
    }

    private void montarMenu() {
        List<ToggleButton> itens = List.of(menuInicio, menuContratos, menuEmpresas, menuAtos, menuNormas,
                menuGraficos, menuColeta, menuAjuda);
        for (int i = 0; i < abas.size(); i++) {
            Aba aba = abas.get(i);
            ToggleButton item = itens.get(i);
            item.setText(aba.getTitulo());
            item.setUserData(aba);
            item.setOnAction(e -> irPara(aba));
            Estilo.dica(item, aba.getDescricao() + "  (Ctrl+" + (i + 1) + ")");
        }
    }

    public void registrarAtalhos(Scene cena) {
        KeyCode[] numeros = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4,
            KeyCode.DIGIT5, KeyCode.DIGIT6, KeyCode.DIGIT7, KeyCode.DIGIT8};
        for (int i = 0; i < abas.size() && i < numeros.length; i++) {
            Aba aba = abas.get(i);
            cena.getAccelerators().put(new KeyCodeCombination(numeros[i], KeyCombination.SHORTCUT_DOWN),
                    () -> irPara(aba));
        }
        cena.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> {
            if (atual != null) {
                atual.focarBusca();
            }
        });
    }

    private void irPara(Aba aba) {
        atual = aba;
        for (javafx.scene.control.Toggle t : menu.getToggles()) {
            if (t.getUserData() == aba) {
                t.setSelected(true);
            }
        }
        filtrosController.mostrar(aba != coleta && aba != ajuda);
        tituloDaPagina.setText(aba.getTitulo());
        descricaoDaPagina.setText(aba.getDescricao());
        if (carregado || aba == ajuda) {
            area.getChildren().setAll(aba.getConteudo());
        } else {
            area.getChildren().setAll(Estilo.vazio("Lendo os diários…", "Isso leva alguns segundos.", null));
        }
    }

    @Override
    public void abrirContratos(Contrato selecionado) {
        irPara(contratos);
        if (selecionado != null) {
            contratos.selecionar(selecionado);
        }
    }

    @Override
    public void abrirEmpresas(String cnpj) {
        irPara(empresas);
        if (cnpj != null) {
            empresas.selecionar(cnpj);
        }
    }

    @Override
    public void abrirAtos(String identidade) {
        irPara(atos);
        if (identidade != null) {
            atos.selecionar(identidade);
        }
    }

    @Override
    public void abrirColeta(String uf) {
        irPara(coleta);
        coleta.mostrarEstado(uf);
    }

    @Override
    public void filtrarEstado(String uf) {
        filtrosController.escolherEstado(uf);
    }

    @Override
    public void limparFiltros() {
        filtrosController.limparTudo();
    }

    private void atualizarTelas() {
        for (Aba a : abas) {
            a.atualizar();
        }
    }

    public void lerDiarios() {
        executar("Lendo os diários…", true);
    }

    public void aoVoltarParaAJanela() {
        if (carregado && !app.isOcupado() && app.getDiarios() != mostrados) {
            reprocessarSemLer();
        }
    }

    private void reprocessarSemLer() {
        executar("Atualizando as telas…", false);
    }

    private void executar(String mensagem, boolean lerPasta) {
        status.setText(mensagem);
        girando.setVisible(true);
        Task<Void> tarefa = new Task<>() {
            @Override
            protected Void call() {
                if (lerPasta) {
                    app.processarPasta();
                }
                return null;
            }
        };
        tarefa.setOnSucceeded(e -> {
            Rotulos.conhecer(app.getFontes().todas());
            acervo.recarregar();
            carregado = true;
            mostrados = app.getDiarios();
            empresas.esquecerFichas();
            filtrosController.recarregar();
            irPara(atual);
            girando.setVisible(false);
            status.setText("Atualizado em " + Rotulos.dataHora(app.getUltimoProcessamento()));
            guardarNoBanco();
        });
        tarefa.setOnFailed(e -> {
            girando.setVisible(false);
            status.setText("Não foi possível ler os diários");
            Alert erro = new Alert(Alert.AlertType.ERROR,
                    "Feche o programa e abra de novo. Se o erro continuar, envie esta mensagem ao grupo:\n\n"
                    + tarefa.getException());
            erro.setHeaderText("Não foi possível ler os diários");
            erro.show();
        });
        Thread t = new Thread(tarefa, "processamento");
        t.setDaemon(true);
        t.start();
    }

    private void guardarNoBanco() {
        Task<Void> gravacao = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                banco.salvar(app.getDiarios(), app.getPainel(), app.getGrafo());
                return null;
            }
        };
        gravacao.setOnSucceeded(e -> graficos.atualizar());
        gravacao.setOnFailed(e -> status.setText("Gráficos indisponíveis: não consegui gravar o banco"));
        Thread t = new Thread(gravacao, "banco");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void abrirPainelWeb() {
        if (servidorWeb == null) {
            servidorWeb = new Servidor(app, banco);
            if (!servidorWeb.iniciar(PORTA_WEB)) {
                servidorWeb = null;
                new Alert(Alert.AlertType.ERROR, "Não consegui abrir o painel no navegador. "
                        + "Talvez o programa já esteja aberto em outra janela.").show();
                return;
            }
        }
        abrirEndereco.accept("http://localhost:" + servidorWeb.getPorta());
    }

    public void encerrar() {
        if (servidorWeb != null) {
            servidorWeb.parar();
        }
    }
}
