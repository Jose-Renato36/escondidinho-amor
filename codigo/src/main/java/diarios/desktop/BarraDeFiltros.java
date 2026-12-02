package diarios.desktop;

import diarios.Aplicacao;
import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;

/**
 * Estado, municipio e periodo, no topo e valendo para todas as telas. O periodo so oferece
 * dias, semanas e meses que tem diario guardado.
 */
final class BarraDeFiltros extends FlowPane {

    private static final String TODOS = "";

    private final Aplicacao app;
    private final Acervo acervo;
    private final Runnable aoMudar;

    private final ComboBox<String> estado = new ComboBox<>();
    private final ComboBox<String> municipio = new ComboBox<>();
    private final ToggleGroup tipos = new ToggleGroup();
    private final ComboBox<Periodo> qual = new ComboBox<>();
    private final Button anterior;
    private final Button seguinte;
    private final HBox navegacao;
    private final Button limpar;
    private final Map<String, Integer> diariosPorEstado = new LinkedHashMap<>();
    private Periodo.Tipo tipo = Periodo.Tipo.TUDO;
    private boolean montando = false;

    BarraDeFiltros(Aplicacao app, Acervo acervo, Runnable aoMudar) {
        super(12, 8);
        this.app = app;
        this.acervo = acervo;
        this.aoMudar = aoMudar;
        getStyleClass().add("barra-filtros");
        setRowValignment(javafx.geometry.VPos.CENTER);

        estado.setPrefWidth(205);
        estado.setVisibleRowCount(16);
        estado.setConverter(texto(this::rotuloDoEstado));
        estado.setAccessibleText("Estado");
        municipio.setPrefWidth(185);
        municipio.setConverter(texto(m -> m.equals(TODOS) ? "Todos os municípios" : Rotulos.municipio(m)));
        municipio.setAccessibleText("Município");
        estado.valueProperty().addListener((o, a, b) -> {
            if (!montando) {
                aplicar(b, TODOS, qual.getValue());
            }
        });
        municipio.valueProperty().addListener((o, a, b) -> {
            if (!montando) {
                aplicar(estado.getValue(), b, qual.getValue());
            }
        });

        HBox segmentos = new HBox(0, segmento("Tudo", Periodo.Tipo.TUDO, "left-pill"),
                segmento("Dia", Periodo.Tipo.DIA, "center-pill"),
                segmento("Semana", Periodo.Tipo.SEMANA, "center-pill"),
                segmento("Mês", Periodo.Tipo.MES, "right-pill"));

        qual.setPrefWidth(250);
        qual.setAccessibleText("Qual período");
        qual.valueProperty().addListener((o, a, b) -> {
            if (!montando && b != null) {
                aplicar(estado.getValue(), municipio.getValue(), b);
            }
        });
        // a lista vai do mais novo para o mais antigo: voltar no tempo e descer na lista
        anterior = Estilo.botao("‹", () -> qual.getSelectionModel().selectNext());
        seguinte = Estilo.botao("›", () -> qual.getSelectionModel().selectPrevious());
        Estilo.dica(anterior, "Período anterior com diários");
        Estilo.dica(seguinte, "Período seguinte com diários");
        navegacao = new HBox(4, anterior, qual, seguinte);
        navegacao.managedProperty().bind(navegacao.visibleProperty());

        limpar = Estilo.botao("Limpar", this::limparTudo);

        getChildren().addAll(grupo("Estado", estado), grupo("Município", municipio),
                grupo("Período", segmentos), navegacao, limpar);
    }

    private static HBox grupo(String nome, javafx.scene.Node controle) {
        Label l = new Label(nome);
        l.getStyleClass().add("sub");
        HBox caixa = new HBox(6, l, controle);
        caixa.setAlignment(Pos.CENTER_LEFT);
        return caixa;
    }

    private static <T> StringConverter<T> texto(java.util.function.Function<T, String> escrever) {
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

    private ToggleButton segmento(String nome, Periodo.Tipo t, String forma) {
        ToggleButton b = new ToggleButton(nome);
        b.getStyleClass().add(forma);
        b.setToggleGroup(tipos);
        b.setUserData(t);
        b.setSelected(t == Periodo.Tipo.TUDO);
        b.setOnAction(e -> {
            b.setSelected(true); // clicar no marcado nao desmarca
            tipo = t;
            aplicar(estado.getValue(), municipio.getValue(), null);
        });
        return b;
    }

    private String rotuloDoEstado(String uf) {
        if (uf.equals(TODOS)) {
            return "Todos os estados";
        }
        int n = diariosPorEstado.getOrDefault(uf, 0);
        return Rotulos.estado(uf) + " (" + uf + ")" + (n == 0 ? " · sem diários" : " · " + n);
    }

    /** Escolha vinda de outra tela, como clicar na barra de um estado. */
    void escolherEstado(String uf) {
        aplicar(uf, TODOS, qual.getValue());
    }

    void limparTudo() {
        tipo = Periodo.Tipo.TUDO;
        tipos.getToggles().get(0).setSelected(true);
        aplicar(TODOS, TODOS, null);
    }

    /** Os diarios mudaram: refaz as listas mantendo o que estava escolhido. */
    void recarregar() {
        String uf = acervo.uf() == null ? TODOS : acervo.uf();
        String mun = acervo.municipio() == null ? TODOS : acervo.municipio();
        aplicar(uf, mun, acervo.periodo());
    }

    /** Ajusta as listas ao que existe e entrega o filtro ao acervo. */
    private void aplicar(String uf, String mun, Periodo desejado) {
        montando = true;
        contarPorEstado();
        // estados com diarios primeiro; os outros continuam na lista, marcados como vazios
        ArrayList<String> estados = new ArrayList<>();
        estados.add(TODOS);
        estados.addAll(diariosPorEstado.keySet());
        for (String sigla : Rotulos.siglas()) {
            if (!diariosPorEstado.containsKey(sigla)) {
                estados.add(sigla);
            }
        }
        estado.setItems(FXCollections.observableArrayList(estados));
        estado.setValue(uf == null ? TODOS : uf);

        ArrayList<String> municipios = new ArrayList<>();
        municipios.add(TODOS);
        ArrayList<String> datas = new ArrayList<>();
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

        ArrayList<Periodo> periodos = tipo == Periodo.Tipo.TUDO
                ? new ArrayList<>() : Periodo.disponiveis(tipo, datas);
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
        ArrayList<String> ufs = new ArrayList<>();
        for (Diario d : app.getDiarios()) {
            ufs.add(Rotulos.uf(d.getMunicipio()));
        }
        for (String sigla : Rotulos.siglas()) {
            int n = java.util.Collections.frequency(ufs, sigla);
            if (n > 0) {
                diariosPorEstado.put(sigla, n);
            }
        }
    }
}
