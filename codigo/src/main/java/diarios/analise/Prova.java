package diarios.analise;

import diarios.etapas.Privacidade;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Prova {

    private static final int ANTES = 220;
    private static final int DEPOIS = 120;
    private static final int TRECHO_MAXIMO = 1400;

    private final String trecho;
    private final List<int[]> marcas;

    private Prova(String trecho, List<int[]> marcas) {
        this.trecho = trecho;
        this.marcas = marcas;
    }

    public static Prova de(Diario diario, Contrato contrato) {
        List<int[]> posicoes = contrato.getTrechos();
        if (posicoes.isEmpty()) {
            return null;
        }
        int primeira = Integer.MAX_VALUE;
        int ultima = 0;
        for (int[] p : posicoes) {
            primeira = Math.min(primeira, p[0]);
            ultima = Math.max(ultima, p[1]);
        }
        String texto = diario.getTextoLimpo();
        StringBuilder trecho = new StringBuilder();
        List<int[]> marcas = new ArrayList<>();
        if (ultima - primeira <= TRECHO_MAXIMO) {
            recortar(texto, Math.max(0, primeira - ANTES), Math.min(texto.length(), ultima + DEPOIS),
                    posicoes, trecho, marcas);
        } else {
            recortar(texto, Math.max(0, primeira - ANTES), Math.min(texto.length(), primeira + DEPOIS * 2),
                    posicoes, trecho, marcas);
            trecho.append("  […]  ");
            recortar(texto, Math.max(0, ultima - ANTES), Math.min(texto.length(), ultima + DEPOIS),
                    posicoes, trecho, marcas);
        }
        marcas.sort((a, b) -> Integer.compare(a[0], b[0]));
        return new Prova(trecho.toString(), marcas);
    }

    private static void recortar(String texto, int de, int ate, List<int[]> posicoes,
                                 StringBuilder trecho, List<int[]> marcas) {
        int base = trecho.length();
        trecho.append(Privacidade.mascararCpf(texto.substring(de, ate).replace('\n', ' ')));
        for (int[] p : posicoes) {
            if (p[0] >= de && p[1] <= ate) {
                marcas.add(new int[] {base + p[0] - de, base + p[1] - de});
            }
        }
    }

    public String getTrecho() {
        return trecho;
    }

    public List<int[]> getMarcas() {
        return Collections.unmodifiableList(marcas);
    }
}
