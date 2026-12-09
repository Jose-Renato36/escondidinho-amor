package diarios.desktop.controller;

import diarios.Aplicacao;
import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.desktop.Acervo;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;

/**
 * Controller da barra de filtros. O periodo so oferece dias, semanas e meses que tem diario
 * guardado.
 */
public class FiltrosController {

    private static final String TODOS = "";

    @FXML private FlowPane raiz;
    @FXML private ToggleGroup tipos;
    @FXML private ComboBox<String> estado;
    @FXML private ComboBox<String> municipio;
    @FXML private ToggleButton tudo;
    @FXML private ToggleButton dia;
    @FXML private ToggleButton semana;
    @FXML private ToggleButton mes;
    @FXML private HBox navegacao;
    @FXML private Button anterior;
    @FXML private ComboBox<Periodo> qual;
    @FXML private Button seguinte;
    @FXML private Button limpar;

    private final Map<String, Integer> diariosPorEstado = new LinkedHashMap<>();
    private Periodo.Tipo tipo = Periodo.Tipo.TUDO;
    private boolean montando = false;
    private Aplicacao app;
    private Acervo acervo;
    private Runnable aoMudar;

    @FXML
    private void initialize() {
        estado.setConverter(texto(this::rotuloDoEstado));
        municipio.setConverter(texto(m -> m.equals(TODOS) ? "Todos os municípios" : Rotulos.municipio(m)));
        estado.valueProperty().addListener((o, antes, agora) -> {
            if (!montando) {
                aplicar(agora, TODOS, qual.getValue());
            }
        });
        municipio.valueProperty().addListener((o, antes, agora) -> {
            if (!montando) {
                aplicar(estado.getValue(), agora, qual.getValue());
            }
        });
        qual.valueProperty().addListener((o, antes, agora) -> {
            if (!montando && agora != null) {
                aplicar(estado.getValue(), municipio.getValue(), agora);
            }
        });
        ligarSegmento(tudo, Periodo.Tipo.TUDO);
        ligarSegmento(dia, Periodo.Tipo.DIA);
        ligarSegmento(semana, Periodo.Tipo.SEMANA);
        ligarSegmento(mes, Periodo.Tipo.MES);
        for (javafx.scene.Node parte : List.of(raiz, navegacao)) {
            parte.managedProperty().bind(parte.visibleProperty());
        }
    }

    /** @param aoMudar o que redesenhar depois que o filtro muda */
    public void iniciar(Aplicacao app, Acervo acervo, Runnable aoMudar) {
        this.app = app;
        this.acervo = acervo;
        this.aoMudar = aoMudar;
    }

    /** Algumas telas nao usam o filtro: nelas a barra some. */
    public void mostrar(boolean visivel) {
        raiz.setVisible(visivel);
    }

    private static <T> StringConverter<T> texto(Function<T, String> escrever) {
        return new StringConverter<>() {
            @Override
            public String toString(T valor) {
                return valor == null ? "" : escrever.apply(valor);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void ligarSegmento(ToggleButton botao, Periodo.Tipo escolhido) {
        botao.setOnAction(e -> {
            botao.setSelected(true); // clicar no marcado nao desmarca
            tipo = escolhido;
            aplicar(estado.getValue(), municipio.getValue(), null);
        });
    }

    private String rotuloDoEstado(String uf) {
        if (uf.equals(TODOS)) {
            return "Todos os estados";
        }
        int n = diariosPorEstado.getOrDefault(uf, 0);
        return Rotulos.estado(uf) + " (" + uf + ")" + (n == 0 ? " · sem diários" : " · " + n);
    }

    /** Escolha vinda de outra tela, como clicar na barra de um estado. */
    public void escolherEstado(String uf) {
        aplicar(uf, TODOS, qual.getValue());
    }

    // a lista vai do mais novo para o mais antigo: voltar no tempo e descer na lista
    @FXML
    private void periodoAnterior() {
        qual.getSelectionModel().selectNext();
    }

    @FXML
    private void periodoSeguinte() {
        qual.getSelectionModel().selectPrevious();
    }

    @FXML
    public void limparTudo() {
        tipo = Periodo.Tipo.TUDO;
        tipos.selectToggle(tudo);
        aplicar(TODOS, TODOS, null);
    }

    /** Os diarios mudaram: refaz as listas mantendo o que estava escolhido. */
    public void recarregar() {
        String uf = acervo.uf() == null ? TODOS : acervo.uf();
        String mun = acervo.municipio() == null ? TODOS : acervo.municipio();
        aplicar(uf, mun, acervo.periodo());
    }

    /** Ajusta as listas ao que existe e entrega o filtro ao acervo. */
    private void aplicar(String uf, String mun, Periodo desejado) {
        montando = true;
        contarPorEstado();
        // estados com diarios primeiro; os outros continuam na lista, marcados como vazios
        List<String> estados = new ArrayList<>();
        estados.add(TODOS);
        estados.addAll(diariosPorEstado.keySet());
        for (String sigla : Rotulos.siglas()) {
            if (!diariosPorEstado.containsKey(sigla)) {
                estados.add(sigla);
            }
        }
        estado.setItems(FXCollections.observableArrayList(estados));
        estado.setValue(uf == null ? TODOS : uf);

        List<String> municipios = new ArrayList<>();
        municipios.add(TODOS);
        List<String> datas = new ArrayList<>();
        for (Diario d : app.getDiarios()) {
            if (!estado.getValue().equals(TODOS) && !estado.getValue().equals(Rotulos.uf(d.getMunicipio()))) {
                continue;
            }
            if (!municipios.contains(d.getMunicipio())) {
                municipios.add(d.getMunicipio());
            }
        }
        municipio.setItems(FXCollections.observableArrayList(municipios));
        municipio.setValue(municipios.contains(mun) ? mun : TODOS);
        municipio.setDisable(municipios.size() == 1);
        for (Diario d : app.getDiarios()) {
            if (municipios.contains(d.getMunicipio())
                    && (municipio.getValue().equals(TODOS) || municipio.getValue().equals(d.getMunicipio()))) {
                datas.add(d.getData());
            }
        }

        List<Periodo> periodos = new ArrayList<>();
        if (tipo != Periodo.Tipo.TUDO) {
            periodos.addAll(Periodo.disponiveis(tipo, new ArrayList<>(datas)));
        }
        qual.setItems(FXCollections.observableArrayList(periodos));
        Periodo escolhido = periodos.contains(desejado) ? desejado : periodos.isEmpty() ? null : periodos.get(0);
        qual.setValue(escolhido);
        navegacao.setVisible(tipo != Periodo.Tipo.TUDO);
        qual.setPromptText("sem diários");
        int i = periodos.indexOf(escolhido);
        anterior.setDisable(i < 0 || i >= periodos.size() - 1);
        seguinte.setDisable(i <= 0);

        acervo.filtrar(estado.getValue().equals(TODOS) ? null : estado.getValue(),
                municipio.getValue().equals(TODOS) ? null : municipio.getValue(),
                escolhido == null ? Periodo.tudo() : escolhido);
        limpar.setDisable(!acervo.temFiltro() && tipo == Periodo.Tipo.TUDO);
        montando = false;
        aoMudar.run();
    }

    private void contarPorEstado() {
        diariosPorEstado.clear();
        List<String> ufs = new ArrayList<>();
        for (Diario d : app.getDiarios()) {
            ufs.add(Rotulos.uf(d.getMunicipio()));
        }
        for (String sigla : Rotulos.siglas()) {
            int n = Collections.frequency(ufs, sigla);
            if (n > 0) {
                diariosPorEstado.put(sigla, n);
            }
        }
    }
}
