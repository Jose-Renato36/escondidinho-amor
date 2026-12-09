package diarios.analise;

import diarios.modelo.Contrato;
import java.math.BigDecimal;

/** Uma empresa e tudo que ela recebeu no periodo, somado por CNPJ. */
public class Fornecedor {

    private static final String SEM_NOME = "(nao identificada)";

    private final String cnpj;
    private String nome;
    private BigDecimal total = BigDecimal.ZERO;
    private int contratos = 0;
    private String primeiraData = "";

    public Fornecedor(String cnpj, String nome) {
        this.cnpj = cnpj;
        this.nome = nome;
    }

    /** O nome da empresa aparece escrito de varias formas; guarda o primeiro que for util. */
    public void somar(Contrato c) {
        total = total.add(c.getValor());
        contratos++;
        if (primeiraData.isEmpty() || c.getData().compareTo(primeiraData) < 0) {
            primeiraData = c.getData();
        }
        if (nome.equals(SEM_NOME)) {
            nome = c.getContratada();
        }
    }

    public String getCnpj()      { return cnpj; }
    public String getNome()      { return nome; }
    public BigDecimal getTotal() { return total; }
    public int getContratos()    { return contratos; }

    /** Data (aaaa-mm-dd) do diario mais antigo em que a empresa aparece contratada. */
    public String getPrimeiraData() { return primeiraData; }

    public String getTotalFormatado() {
        return Contrato.formatarReal(total);
    }
}
