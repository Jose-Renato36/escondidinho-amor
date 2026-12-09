package diarios.desktop;

import atlantafx.base.controls.ToggleSwitch;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Styles;
import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.desktop.controller.AjudaController;
import diarios.desktop.controller.AtosController;
import diarios.desktop.controller.ColetaController;
import diarios.desktop.controller.ContratosController;
import diarios.desktop.controller.EmpresasController;
import diarios.desktop.controller.GraficosController;
import diarios.desktop.controller.InicioController;
import diarios.desktop.controller.NormasController;
import diarios.empresas.ClienteBrasilApi;
import diarios.empresas.ServicoEmpresas;
import diarios.modelo.Contrato;
import diarios.persistencia.Banco;
import diarios.servidor.Servidor;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Janela desktop (JavaFX). Usa a mesma Aplicacao do painel web: a logica de leitura,
 * analise e coleta nao foi duplicada, so ganhou outra tela.
 */
public class Janela extends Application implements Navegador {

    private static final int PORTA_WEB = 8080;

    // desenhos simples de 16x16 para reconhecer cada tela de relance
    private static final String ICONE_INICIO = "M8 1 L15 7 H13 V15 H9.5 V10.5 H6.5 V15 H3 V7 H1 Z";
    private static final String ICONE_CONTRATOS = "M3 1 H10 L13 4 V15 H3 Z M5 7 H11 V8.5 H5 Z M5 10.5 H11 V12 H5 Z";
    private static final String ICONE_EMPRESAS = "M2 15 V2 H9 V6 H14 V15 Z M4 4 H7 V5.5 H4 Z M4 7.5 H7 V9 H4 Z M4 11 H7 V12.5 H4 Z M10.5 8 H12.5 V9.5 H10.5 Z M10.5 11 H12.5 V12.5 H10.5 Z";
    private static final String ICONE_ATOS = "M1 3 H15 V5 H1 Z M1 7 H15 V9 H1 Z M1 11 H10 V13 H1 Z";
    private static final String ICONE_NORMAS = "M7 1 H9 V3 H14 V4.5 H9 V13 H12 V15 H4 V13 H7 V4.5 H2 V3 H7 Z M0 10 L3 5 L6 10 Z M10 10 L13 5 L16 10 Z";
    private static final String ICONE_GRAFICOS = "M1 15 V8 H4 V15 Z M6.5 15 V1 H9.5 V15 Z M12 15 V5 H15 V15 Z";
    private static final String ICONE_BUSCAR = "M7 1 H9 V8 L11.5 5.5 L13 7 L8 12 L3 7 L4.5 5.5 L7 8 Z M2 13 H14 V15 H2 Z";
    private static final String ICONE_AJUDA = "M8 0 A8 8 0 1 0 8.01 0 Z M7 11 H9 V13 H7 Z M5 6 C5 2 11 2 11 6 C11 8 9 8 9 10 H7 C7 7.5 9 7.500 9 6 C9 4.500 7 4.500 7 6 Z";

    private final Aplicacao app = new Aplicacao();
    private final ArrayList<Aba> abas = new ArrayList<>();
    private Banco banco;
    private Servidor servidorWeb;

    private ContratosController contratos;
    private EmpresasController empresas;
    private AtosController atos;
    private ColetaController coleta;
    private GraficosController graficos;
    private Acervo acervo;
    private BarraDeFiltros filtros;

    private final Label status = new Label();
    private final ProgressIndicator girando = new ProgressIndicator();
    private final Label tituloDaPagina = new Label();
    private final Label descricaoDaPagina = new Label();
    private final StackPane area = new StackPane();
    private final ToggleGroup menu = new ToggleGroup();
    private Aba atual;
    private boolean carregado = false;
    private java.util.List<diarios.modelo.Diario> mostrados = null; // o que as telas exibem

    @Override
    public void start(Stage palco) {
        abrirBanco();
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        Rotulos.conhecer(app.getFontes().todas());

        ServicoEmpresas servico = new ServicoEmpresas(banco, new ClienteBrasilApi());
        acervo = new Acervo(app, servico);
        filtros = new BarraDeFiltros(app, acervo, this::atualizarTelas);
        montarTelas(servico);

        BorderPane raiz = new BorderPane();
        raiz.setLeft(montarLateral());
        raiz.setCenter(montarPagina());

        Rectangle2D util = Screen.getPrimary().getVisualBounds();
        TamanhoDaJanela tamanho = TamanhoDaJanela.para(util.getWidth(), util.getHeight());
        if (tamanho.isMaximizada()) {
            raiz.getStyleClass().add("compacta");
        }
        Scene cena = new Scene(raiz, tamanho.getLargura(), tamanho.getAltura());
        cena.getStylesheets().add(Estilo.css());
        registrarAtalhos(cena);
        palco.setTitle("Diários Oficiais — o que as prefeituras publicaram");
        palco.setMinWidth(tamanho.getLarguraMinima());
        palco.setMinHeight(tamanho.getAlturaMinima());
        palco.setScene(cena);
        palco.setMaximized(tamanho.isMaximizada());
        palco.show();
        // uma busca feita pelo navegador muda os dados: ao voltar para a janela, redesenha
        palco.focusedProperty().addListener((o, antes, focada) -> {
            if (focada && carregado && !app.isOcupado() && app.getDiarios() != mostrados) {
                reprocessarSemLer();
            }
        });

        irPara(abas.get(0));
        executar("Lendo os diários…", true);
    }

    /** Carrega cada tela do seu .fxml e entrega ao Controller o que ele precisa. */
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
        AjudaController ajuda = carregar("ajuda.fxml");

        // a ordem aqui e a ordem do menu e dos atalhos Ctrl+1 a Ctrl+8
        abas.addAll(java.util.List.of(inicio, contratos, empresas, atos, normas, graficos, coleta, ajuda));
    }

    /** O FXMLLoader le o arquivo, cria os componentes e o Controller indicado em fx:controller. */
    private static <T> T carregar(String arquivo) {
        FXMLLoader leitor = new FXMLLoader(Janela.class.getResource("/diarios/fxml/" + arquivo));
        try {
            leitor.load();
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui montar a tela " + arquivo, e);
        }
        return leitor.getController();
    }

    private VBox montarLateral() {
        Label marca = new Label("Diários Oficiais");
        marca.getStyleClass().add("marca");
        Label sub = new Label("gastos e normas das cidades");
        sub.getStyleClass().addAll("sub", Styles.TEXT_SMALL);

        VBox lateral = new VBox(3, marca, sub, espaco(14));
        lateral.getStyleClass().add("lateral");
        lateral.setPrefWidth(214);
        lateral.setMinWidth(214);

        String[] icones = {ICONE_INICIO, ICONE_CONTRATOS, ICONE_EMPRESAS, ICONE_ATOS, ICONE_NORMAS,
            ICONE_GRAFICOS, ICONE_BUSCAR, ICONE_AJUDA};
        for (int i = 0; i < abas.size(); i++) {
            Aba aba = abas.get(i);
            ToggleButton item = new ToggleButton(aba.getTitulo(), icone(icones[i]));
            item.getStyleClass().add("nav");
            item.setMaxWidth(Double.MAX_VALUE);
            item.setToggleGroup(menu);
            item.setUserData(aba);
            item.setOnAction(e -> irPara(aba));
            Estilo.dica(item, aba.getDescricao() + "  (Ctrl+" + (i + 1) + ")");
            lateral.getChildren().add(item);
        }

        Region folga = new Region();
        VBox.setVgrow(folga, Priority.ALWAYS);

        ToggleSwitch escuro = new ToggleSwitch("Modo escuro");
        escuro.selectedProperty().addListener((o, antes, agora) -> setUserAgentStylesheet(
                agora ? new PrimerDark().getUserAgentStylesheet() : new PrimerLight().getUserAgentStylesheet()));

        Button web = Estilo.botao("Abrir no navegador", this::abrirPainelWeb);
        web.setMaxWidth(Double.MAX_VALUE);

        lateral.getChildren().addAll(folga, escuro, espaco(6), web);
        return lateral;
    }

    private static Node icone(String desenho) {
        SVGPath p = new SVGPath();
        p.setContent(desenho);
        p.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        p.getStyleClass().add("icone");
        StackPane caixa = new StackPane(p);
        caixa.setMinSize(18, 18);
        caixa.setPrefSize(18, 18);
        return caixa;
    }

    private BorderPane montarPagina() {
        tituloDaPagina.getStyleClass().add(Styles.TITLE_3);
        descricaoDaPagina.getStyleClass().add("sub");
        descricaoDaPagina.setWrapText(true);
        status.getStyleClass().addAll("sub", Styles.TEXT_SMALL);
        status.setMinWidth(Region.USE_PREF_SIZE);
        girando.setPrefSize(18, 18);
        girando.managedProperty().bind(girando.visibleProperty());

        VBox titulos = new VBox(2, tituloDaPagina, descricaoDaPagina);
        HBox.setHgrow(titulos, Priority.ALWAYS);
        HBox andamento = new HBox(8, girando, status);
        andamento.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        HBox cabecalho = new HBox(16, titulos, andamento);
        cabecalho.getStyleClass().add("cabecalho");
        cabecalho.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        area.getStyleClass().add("pagina");
        BorderPane pagina = new BorderPane(area);
        filtros.managedProperty().bind(filtros.visibleProperty());
        pagina.setTop(new VBox(cabecalho, filtros));
        return pagina;
    }

    private void registrarAtalhos(Scene cena) {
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

    /** Troca de tela e mantem o menu marcando onde a pessoa esta, venha ela de onde vier. */
    private void irPara(Aba aba) {
        atual = aba;
        for (javafx.scene.control.Toggle t : menu.getToggles()) {
            if (t.getUserData() == aba) {
                t.setSelected(true);
            }
        }
        filtros.setVisible(aba != coleta && !(aba instanceof AjudaController));
        tituloDaPagina.setText(aba.getTitulo());
        descricaoDaPagina.setText(aba.getDescricao());
        if (carregado || aba instanceof AjudaController) {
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
        filtros.escolherEstado(uf);
    }

    @Override
    public void limparFiltros() {
        filtros.limparTudo();
    }

    /** O filtro mudou: todas as telas se redesenham com o novo recorte. */
    private void atualizarTelas() {
        for (Aba a : abas) {
            a.atualizar();
        }
    }

    private static Region espaco(double altura) {
        Region r = new Region();
        r.setMinHeight(altura);
        return r;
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

    /** A coleta ja processou a pasta sozinha; aqui so grava no banco e redesenha. */
    private void reprocessarSemLer() {
        executar("Atualizando as telas…", false);
    }

    /** Roda o trabalho pesado fora da thread da interface e so depois mexe nas telas. */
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
            empresas.esquecerFichas(); // consultas feitas no navegador passam a aparecer
            filtros.recarregar(); // redesenha todas as telas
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

    /** Grava depois que a tela ja apareceu: a pessoa nao espera o disco. So os graficos usam o banco. */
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
        getHostServices().showDocument("http://localhost:" + servidorWeb.getPorta());
    }

    @Override
    public void stop() throws Exception {
        if (servidorWeb != null) {
            servidorWeb.parar();
        }
        if (banco != null) {
            banco.close();
        }
    }
}
