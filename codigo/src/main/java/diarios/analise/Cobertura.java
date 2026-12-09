package diarios.analise;

import diarios.modelo.Decisao;
import diarios.modelo.Diario;

public class Cobertura {

    private int lidos = 0;
    private int utilizaveis = 0;
    private int recusados = 0;
    private int totalAtos = 0;
    private int duvidosos = 0;

    public void registrarRecusa() {
        lidos++;
        recusados++;
    }

    public void registrarProcessado(Diario d) {
        lidos++;
        utilizaveis++;
        totalAtos += d.getAtos().size();
        duvidosos += d.contar(Decisao.DUVIDOSO);
    }

    public int getLidos()       { return lidos; }
    public int getUtilizaveis() { return utilizaveis; }
    public int getRecusados()   { return recusados; }
    public int getTotalAtos()   { return totalAtos; }
    public int getDuvidosos()   { return duvidosos; }
}
