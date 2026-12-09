package diarios;

import diarios.extratores.ExtratorCnpj;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Quanto o PainelContratos acerta, medido nos diarios reais contra o gabarito.csv. */
class TestesQualidade {

    // Pisos um pouco abaixo do medido: o teste falha se a qualidade piorar.
    private static final double PRECISAO_MINIMA = 0.95;
    private static final double REVOCACAO_MINIMA = 0.95;
    private static final double VALOR_CERTO_MINIMO = 0.95;

    private static Aplicacao app;
    /** identidade do ato -> "arquivo;posicao" */
    private static final Map<String, String> ONDE = new HashMap<>();

    @BeforeAll
    static void processarOsDiarios() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
        app = new Aplicacao();
        app.processarPasta();
        for (Diario d : app.getDiarios()) {
            for (Ato a : d.getAtos()) {
                ONDE.put(a.getIdentidade(), d.getArquivo() + ";" + a.getPosicao());
            }
        }
    }

    @Test
    @DisplayName("resolucao com acento vira ato proprio e nao empresta o R$ 145,00 do extrato")
    void tituloComAcentoSeparaOAto() {
        boolean achou = app.getDiarios().stream().flatMap(d -> d.getAtos().stream())
                .anyMatch(a -> a.getTitulo().startsWith("RESOLUÇÃO CMAS-BH Nº 028/2026"));
        assertTrue(achou, "a resolucao do CMAS deve ser um ato separado");
        for (Contrato c : app.getPainel().getContratos()) {
            assertFalse(c.getValor().compareTo(new BigDecimal("145.00")) == 0, "valor/hora de outro ato virou contrato: " + c);
            assertFalse(c.getCnpj().equals("10.987.990/0001-66"), "associacao inscrita virou contratada");
        }
    }

    @Test
    @DisplayName("valor depois do fecho de uma publicacao nao e pareado com CNPJ de antes")
    void fechoSeparaPublicacoes() {
        for (Contrato c : app.getPainel().getContratos()) {
            assertFalse(c.getCnpj().equals("39.316.457/0001-45"), "notificacao virou contrato: " + c);
            assertFalse(c.getCnpj().equals("60.860.087/0031-14"), "cancelamento de licenca virou contrato: " + c);
        }
    }

    @Test
    @DisplayName("CNPJ quebrado em duas linhas e reconhecido, sem a quebra no valor")
    void cnpjQuebradoEmDuasLinhas() {
        String texto = "CNPJ: 23.929.719/0001-\n07. Valor";
        List<Fato> achados = new ExtratorCnpj().extrair(texto);
        assertEquals(1, achados.size());
        assertEquals("23.929.719/0001-07", achados.get(0).getValor());
        assertEquals("23.929.719/0001-\n07",
                texto.substring(achados.get(0).getInicio(), achados.get(0).getFim()));
        assertEquals(0, new ExtratorCnpj().extrair("23.929.719/0001- 07").size(), "so espaco nao e quebra");
    }

    @Test
    @DisplayName("preco unitario nao vira valor do contrato")
    void precoUnitarioNaoEContrato() {
        // "R$ 6,28 R$ 8.792,00": o segundo e o total
        assertEquals(new BigDecimal("8792.00"), valorDe("00.874.929/0001-40"));
        // tabela com varios itens: vale o "valor da adjudicacao", nao a linha mais proxima
        assertEquals(new BigDecimal("191283.00"), valorDe("26.395.502/0001-52"));
    }

    @Test
    @DisplayName("o trecho 'onde se le' de uma retificacao nao conta")
    void textoSubstituidoNaoConta() {
        for (Contrato c : app.getPainel().getContratos()) {
            assertFalse(c.getValor().compareTo(new BigDecimal("76381.00")) == 0, "valor antigo virou contrato: " + c);
        }
        assertEquals(new BigDecimal("63027.50"), valorDe("23.929.719/0001-07"));
    }

    private static BigDecimal valorDe(String cnpj) {
        for (Contrato c : app.getPainel().getContratos()) {
            if (c.getCnpj().equals(cnpj)) {
                return c.getValor();
            }
        }
        throw new AssertionError("sem contrato para " + cnpj);
    }

    @Test
    @DisplayName("quem venceu varios lotes tem a soma deles")
    void lotesSaoSomados() {
        assertEquals(new BigDecimal("242524.83"), valorDe("11.292.106/0001-22"));
        assertEquals(new BigDecimal("1227000.00"), valorDe("45.203.145/0001-28"));
    }

    @Test
    @DisplayName("tabela de homologacao sem R$ e lida pela coluna homologado")
    void tabelaDeHomologacao() {
        assertEquals(new BigDecimal("552.00"), valorDe("17.263.096/0001-83", "homologado"));
    }

    @Test
    @DisplayName("a mesma compra em ata e homologacao conta uma vez")
    void compraPublicadaDuasVezes() {
        int vezes = 0;
        for (Contrato c : app.getPainel().getContratos()) {
            if (c.getCnpj().equals("23.929.719/0001-07")) {
                vezes++;
                assertEquals(1, c.getOutrasPublicacoes().size());
            }
        }
        assertEquals(1, vezes);
    }

    private static BigDecimal valorDe(String cnpj, String comoContem) {
        for (Contrato c : app.getPainel().getContratos()) {
            if (c.getCnpj().equals(cnpj) && c.getComoFoiLido().contains(comoContem)) {
                return c.getValor();
            }
        }
        throw new AssertionError("sem contrato para " + cnpj);
    }

    @Test
    @DisplayName("numero de oficio com formato parecido nao vira CNPJ")
    void numeroDeOficioNaoECnpj() {
        assertEquals(0, new ExtratorCnpj().extrair("Oficio 01891.002.804/2026-0001").size());
    }

    @Test
    @DisplayName("precisao e revocacao contra o gabarito")
    void medirContraOGabarito() throws IOException {
        Map<String, Set<BigDecimal>> esperados = new HashMap<>();
        Set<String> atosAnotados = new HashSet<>();
        for (String linha : lerGabarito().split("\\R")) {
            if (linha.isBlank() || linha.startsWith("#") || linha.startsWith("arquivo;")) {
                continue;
            }
            String[] campo = linha.split(";", -1);
            atosAnotados.add(campo[0] + ";" + campo[1]);
            if (campo[2].equals("-")) {
                continue;
            }
            Set<BigDecimal> valores = new HashSet<>();
            for (String v : campo[3].split("\\|")) {
                valores.add(new BigDecimal(v).setScale(2));
            }
            esperados.put(campo[0] + ";" + campo[1] + ";" + campo[2], valores);
        }

        // se a limpeza ou a fragmentacao mudarem, o gabarito precisa ser revisto
        Set<String> atosComCnpj = new HashSet<>();
        for (Diario d : app.getDiarios()) {
            for (Ato a : d.getAtos()) {
                if (!a.getFatosDoTipo(TipoFato.CNPJ).isEmpty()) {
                    atosComCnpj.add(d.getArquivo() + ";" + a.getPosicao());
                }
            }
        }
        assertEquals(atosAnotados, atosComCnpj, "gabarito desatualizado: atos com CNPJ mudaram");

        Map<String, Set<BigDecimal>> achados = new HashMap<>();
        for (Contrato c : app.getPainel().getContratos()) {
            List<String> publicacoes = new ArrayList<>(c.getOutrasPublicacoes());
            publicacoes.add(c.getIdentidadeAto());
            for (String ato : publicacoes) {
                achados.computeIfAbsent(ONDE.get(ato) + ";" + c.getCnpj(), k -> new HashSet<>())
                        .add(c.getValor());
            }
        }

        int certos = 0;
        int comValorCerto = 0;
        for (Map.Entry<String, Set<BigDecimal>> a : achados.entrySet()) {
            Set<BigDecimal> aceitos = esperados.get(a.getKey());
            if (aceitos == null) {
                System.out.println("falso positivo: " + a.getKey() + " " + a.getValue());
                continue;
            }
            certos++;
            if (aceitos.containsAll(a.getValue())) {
                comValorCerto++;
            } else {
                System.out.println("valor errado: " + a.getKey() + " " + a.getValue());
            }
        }
        for (String chave : esperados.keySet()) {
            if (!achados.containsKey(chave)) {
                System.out.println("nao achou: " + chave);
            }
        }

        double precisao = (double) certos / achados.size();
        double revocacao = (double) certos / esperados.size();
        double valorCerto = (double) comValorCerto / certos;
        System.out.printf("precisao %d/%d = %.2f | revocacao %d/%d = %.2f | valor certo %d/%d = %.2f%n",
                certos, achados.size(), precisao, certos, esperados.size(), revocacao,
                comValorCerto, certos, valorCerto);
        assertTrue(precisao >= PRECISAO_MINIMA, "precisao caiu: " + precisao);
        assertTrue(revocacao >= REVOCACAO_MINIMA, "revocacao caiu: " + revocacao);
        assertTrue(valorCerto >= VALOR_CERTO_MINIMO, "acerto de valor caiu: " + valorCerto);
    }

    private static String lerGabarito() throws IOException {
        try (InputStream entrada = TestesQualidade.class.getResourceAsStream("/gabarito.csv")) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
