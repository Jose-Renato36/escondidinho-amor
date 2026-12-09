package diarios.coleta;


public class ResultadoColeta {

    private int baixados = 0;
    private int semTexto = 0;
    private int jaExistiam = 0;
    private boolean falhouRede = false;
    private boolean pulada = false;
    private String motivoFalha = "";

    public void contarBaixado()         { baixados++; }
    public void contarSemTexto()        { semTexto++; }
    public void contarJaExistia()       { jaExistiam++; }

    public void marcarFalhaDeRede(String motivo) {
        falhouRede = true;
        motivoFalha = motivo;
    }

    public int getBaixados()                 { return baixados; }
    public int getSemTexto()                 { return semTexto; }
    public int getJaExistiam()               { return jaExistiam; }
    public boolean isFalhouRede()            { return falhouRede; }
    public boolean isPulada()                { return pulada; }
    public void marcarPulada()               { pulada = true; }
    public String getMotivoFalha()           { return motivoFalha; }
}
