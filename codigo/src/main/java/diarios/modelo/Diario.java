package diarios.modelo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Diario {

    private final String arquivo;
    private final String municipio;
    private final String data;
    private String textoBruto;
    private Path origem = null; // de onde reler o texto bruto, se ele for liberado
    private final int linhasOriginais;

    private String textoLimpo = "";
    private int linhasRemovidas = 0;
    private int titulosCandidatos = 0;
    private int titulosDescartados = 0;

    private final List<Ato> atos = new ArrayList<>();

    private boolean utilizavel = true;
    private String motivoRecusa = "";
    private String evidenciaRecusa = "";
    private boolean processado = false;

    public Diario(String arquivo, String municipio, String data, String textoBruto) {
        this.arquivo = Exigir.preenchido(arquivo, "arquivo");
        this.municipio = Exigir.preenchido(municipio, "município");
        this.data = Exigir.preenchido(data, "data");
        this.textoBruto = Exigir.presente(textoBruto, "texto");
        this.linhasOriginais = textoBruto.split("\n").length;
    }

    public void registrarLimpeza(String textoLimpo, int linhasRemovidas) {
        this.textoLimpo = textoLimpo;
        this.linhasRemovidas = linhasRemovidas;
    }

    public void registrarFragmentacao(int candidatos, int descartados) {
        this.titulosCandidatos = candidatos;
        this.titulosDescartados = descartados;
    }

    public void recusar(String motivo) {
        this.utilizavel = false;
        this.motivoRecusa = motivo;
    }

    public void adicionarAto(Ato a) {
        atos.add(a);
    }

    public int contar(Decisao decisao) {
        int n = 0;
        for (Ato a : atos) {
            if (a.getDecisao() == decisao) {
                n++;
            }
        }
        return n;
    }

    public String getArquivo()          { return arquivo; }
    public String getMunicipio()        { return municipio; }
    public String getData()             { return data; }
    /** O texto como veio do arquivo. Depois de processado ele sai da memoria e e relido do disco. */
    public String getTextoBruto() {
        if (textoBruto != null) {
            return textoBruto;
        }
        try {
            return Files.readString(origem, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "(não consegui reler o arquivo: " + e.getMessage() + ")";
        }
    }

    public void lembrarOrigem(Path arquivoNoDisco) {
        this.origem = arquivoNoDisco;
    }

    /** Fim do processamento: o texto bruto ocupa memoria a toa se da para reler. */
    public void concluir() {
        processado = true;
        if (origem != null) {
            textoBruto = null;
        }
    }

    public boolean isProcessado()       { return processado; }
    public void guardarEvidencia(String evidencia) { this.evidenciaRecusa = evidencia; }
    public String getEvidenciaRecusa()  { return evidenciaRecusa; }
    public String getTextoLimpo()       { return textoLimpo; }
    public int getLinhasRemovidas()     { return linhasRemovidas; }
    public int getLinhasOriginais()     { return linhasOriginais; }
    public int getTitulosCandidatos()   { return titulosCandidatos; }
    public int getTitulosDescartados()  { return titulosDescartados; }
    public List<Ato> getAtos()          { return Collections.unmodifiableList(atos); }
    public boolean isUtilizavel()       { return utilizavel; }
    public String getMotivoRecusa()     { return motivoRecusa; }

    @Override
    public String toString() {
        if (!utilizavel) {
            return municipio + " " + data + "  RECUSADO: " + motivoRecusa;
        }
        return municipio + " " + data + "  " + atos.size() + " atos";
    }
}
