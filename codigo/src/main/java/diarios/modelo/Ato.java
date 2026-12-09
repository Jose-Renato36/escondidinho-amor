package diarios.modelo;

import diarios.extratores.Extrator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Ato {

    private final String municipio;
    private final String dataDiario;
    private final String especie;
    private final String numero;
    private final String titulo;
    private final String texto;
    private final int posicaoNoDiario;

    private final List<Fato> fatos = new ArrayList<>();

    private Decisao decisao = Decisao.DUVIDOSO;
    private String motivo = "ainda nao avaliado";
    private String desambiguador = "";
    private String assunto = null;
    private String textoDeBusca = null;

    public Ato(String municipio, String dataDiario, String especie, String numero,
               String titulo, String texto, int posicaoNoDiario) {
        this.municipio = Exigir.preenchido(municipio, "município");
        this.dataDiario = Exigir.preenchido(dataDiario, "data");
        this.especie = Exigir.preenchido(especie, "espécie");
        this.numero = Exigir.presente(numero, "número");
        this.titulo = Exigir.presente(titulo, "título");
        this.texto = Exigir.presente(texto, "texto");
        this.posicaoNoDiario = Exigir.naoNegativo(posicaoNoDiario, "posição");
    }

    public String getIdentidade() {
        String num = numero.isEmpty() ? "s-num@" + posicaoNoDiario : numero;
        return municipio + ":" + especie.toLowerCase() + ":" + num + ":" + dataDiario
                + desambiguador;
    }

    public void desambiguar(int ordem) {
        this.desambiguador = "#" + ordem;
    }

    public void adicionarFato(Fato f) {
        fatos.add(f);
    }

    public List<Fato> getFatos() {
        return Collections.unmodifiableList(fatos);
    }

    public List<Fato> getFatosDoTipo(TipoFato tipo) {
        List<Fato> achados = new ArrayList<>();
        for (Fato f : fatos) {
            if (f.getTipo() == tipo) {
                achados.add(f);
            }
        }
        return achados;
    }

    public void decidir(Decisao decisao, String motivo) {
        this.decisao = decisao;
        this.motivo = motivo;
    }

    /** Preenchido por Assunto na primeira consulta; null enquanto ninguem perguntou. */
    public String getAssunto()                 { return assunto; }
    public void guardarAssunto(String assunto) { this.assunto = assunto; }

    /** Titulo e texto em minusculas e sem acento, montado so se alguem fizer uma busca. */
    public String getTextoDeBusca() {
        if (textoDeBusca == null) {
            textoDeBusca = Extrator.semAcento((titulo + "\n" + texto).toLowerCase());
        }
        return textoDeBusca;
    }

    public String getMunicipio()  { return municipio; }
    public String getDataDiario() { return dataDiario; }
    public String getEspecie()    { return especie; }
    public String getNumero()     { return numero; }
    public String getTitulo()     { return titulo; }
    public String getTexto()      { return texto; }
    public Decisao getDecisao()   { return decisao; }
    public String getMotivo()     { return motivo; }
    public int getPosicao()       { return posicaoNoDiario; }

    @Override
    public boolean equals(Object outro) {
        if (this == outro) {
            return true;
        }
        if (!(outro instanceof Ato)) {
            return false;
        }
        return getIdentidade().equals(((Ato) outro).getIdentidade());
    }

    @Override
    public int hashCode() {
        return getIdentidade().hashCode();
    }

    @Override
    public String toString() {
        return String.format("%-9s %-46s %d fatos", decisao, getIdentidade(), fatos.size());
    }
}
