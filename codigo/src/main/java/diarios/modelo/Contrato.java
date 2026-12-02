package diarios.modelo;

import java.util.ArrayList;

public class Contrato {

    private final String municipio;
    private final String data;
    private final String cnpj;
    private final String contratada;
    private final String papel;
    private final double valor;
    private final String processo;
    private final String identidadeAto;

    private final ArrayList<int[]> trechos = new ArrayList<>();
    private final ArrayList<String> outrasPublicacoes = new ArrayList<>();
    private String comoFoiLido = "";

    public Contrato(String municipio, String data, String cnpj, String contratada,
                    String papel, double valor, String processo, String identidadeAto) {
        this.municipio = municipio;
        this.data = data;
        this.cnpj = cnpj;
        this.contratada = contratada;
        this.papel = papel;
        this.valor = valor;
        this.processo = processo;
        this.identidadeAto = identidadeAto;
    }

    /** Guarda de onde o valor saiu: posicoes no texto limpo do diario e a explicacao. */
    public void anotarLeitura(ArrayList<int[]> posicoes, String como) {
        trechos.clear();
        trechos.addAll(posicoes);
        comoFoiLido = como;
    }

    /** A mesma contratacao publicada em outro ato (ata e homologacao, por exemplo). */
    public void tambemPublicadoEm(String identidade) {
        outrasPublicacoes.add(identidade);
    }

    public String getPapel() { return papel; }

    public String getMunicipio()     { return municipio; }
    public String getData()          { return data; }
    public String getCnpj()          { return cnpj; }
    public String getContratada()    { return contratada; }
    public double getValor()         { return valor; }
    public String getProcesso()      { return processo; }
    public String getIdentidadeAto() { return identidadeAto; }
    public String getComoFoiLido()   { return comoFoiLido; }
    public ArrayList<int[]> getTrechos()             { return trechos; }
    public ArrayList<String> getOutrasPublicacoes()  { return outrasPublicacoes; }

    public static String formatarReal(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", v);
        int ponto = s.indexOf('.');
        String inteiro = s.substring(0, ponto);
        String centavos = s.substring(ponto + 1);

        StringBuilder comPonto = new StringBuilder();
        int digitos = 0;
        for (int i = inteiro.length() - 1; i >= 0; i--) {
            comPonto.insert(0, inteiro.charAt(i));
            digitos++;
            if (digitos % 3 == 0 && i > 0) {
                comPonto.insert(0, '.');
            }
        }
        return "R$ " + comPonto + "," + centavos;
    }

    @Override
    public String toString() {
        return String.format("%-20s %-38s %18s  %s",
                cnpj, contratada, formatarReal(valor), processo);
    }
}
