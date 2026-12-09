package diarios.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Contrato {

    private final String municipio;
    private final String data;
    private final String cnpj;
    private final String contratada;
    private final String papel;
    private final BigDecimal valor; // dinheiro: BigDecimal, que nao erra centavos como o double
    private final String processo;
    private final String identidadeAto;

    private final List<int[]> trechos = new ArrayList<>();
    private final List<String> outrasPublicacoes = new ArrayList<>();
    private String comoFoiLido = "";

    public Contrato(String municipio, String data, String cnpj, String contratada,
                    String papel, BigDecimal valor, String processo, String identidadeAto) {
        this.municipio = Exigir.preenchido(municipio, "município");
        this.data = Exigir.preenchido(data, "data");
        this.cnpj = Exigir.preenchido(cnpj, "CNPJ");
        this.contratada = Exigir.presente(contratada, "contratada");
        this.papel = Exigir.presente(papel, "papel");
        this.valor = Exigir.presente(valor, "valor");
        if (valor.signum() < 0) {
            throw new IllegalArgumentException("valor não pode ser negativo: " + valor);
        }
        this.processo = Exigir.presente(processo, "processo");
        this.identidadeAto = Exigir.presente(identidadeAto, "ato");
    }

    /** Guarda de onde o valor saiu: posicoes no texto limpo do diario e a explicacao. */
    public void anotarLeitura(List<int[]> posicoes, String como) {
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
    public BigDecimal getValor()     { return valor; }
    public String getProcesso()      { return processo; }
    public String getIdentidadeAto() { return identidadeAto; }
    public String getComoFoiLido()   { return comoFoiLido; }
    // so de leitura: quem recebe pode percorrer, mas nao mexer no que e do contrato
    public List<int[]> getTrechos()             { return Collections.unmodifiableList(trechos); }
    public List<String> getOutrasPublicacoes()  { return Collections.unmodifiableList(outrasPublicacoes); }

    public static String formatarReal(BigDecimal v) {
        String s = v.setScale(2, RoundingMode.HALF_UP).toPlainString();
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
