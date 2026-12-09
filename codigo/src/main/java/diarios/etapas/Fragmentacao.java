package diarios.etapas;

import diarios.extratores.Extrator;
import diarios.modelo.Ato;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Fragmentacao {

    private static final String[] ESPECIES = {
        "DECRETO", "LEI COMPLEMENTAR", "LEI", "PORTARIA", "RESOLUCAO", "EDITAL",
        "INSTRUCAO NORMATIVA", "EXTRATO", "TERMO", "AVISO", "ATO", "ORDEM DE SERVICO",
        "DELIBERACAO", "COMUNICADO", "RETIFICACAO"
    };

    private static final String INICIAIS = iniciaisDasEspecies();

    private static final int CORPO_MINIMO = 200;
    private static final int TITULO_MAXIMO = 120;
    private static final int PARAGRAFO_MINIMO = 60;

    private static final String[] FIM_CORTADO = {
        ",", " do", " da", " no", " na", " ao", " o", " a", " de", " e", " pelo", " pela", " à"
    };

    private int candidatos = 0;
    private int descartados = 0;

    public void fragmentar(Diario diario) {
        String texto = diario.getTextoLimpo();
        List<Integer> inicios = new ArrayList<>();
        List<String> titulos = new ArrayList<>();
        List<String> especies = new ArrayList<>();

        int posicao = 0;
        String anterior = "";
        Map<String, Integer> vezes = new HashMap<>();
        for (String linha : texto.split("\n")) {
            String s = linha.trim();
            String especie = s.length() <= TITULO_MAXIMO ? especieDaLinha(s) : null;
            if (especie != null && !ehContinuacaoDeFrase(s, anterior)) {
                inicios.add(posicao);
                titulos.add(s);
                especies.add(especie);
            }
            if (!s.isEmpty()) {
                anterior = s;
            }
            posicao += linha.length() + 1;
        }

        candidatos = inicios.size();
        descartados = 0;

        for (int i = 0; i < inicios.size(); i++) {
            int comeco = inicios.get(i);
            int fim = (i + 1 < inicios.size()) ? inicios.get(i + 1) : texto.length();
            String bloco = texto.substring(comeco, fim);

            if (!temCorpo(bloco, titulos.get(i))) {
                descartados++;
                continue;
            }
            Ato novo = new Ato(diario.getMunicipio(), diario.getData(),
                    especies.get(i), numeroDoTitulo(titulos.get(i)),
                    titulos.get(i), bloco, comeco);
            int repeticoes = vezes.merge(novo.getIdentidade(), 1, Integer::sum);
            if (repeticoes > 1) {
                novo.desambiguar(repeticoes);
            }
            diario.adicionarAto(novo);
        }
        diario.registrarFragmentacao(candidatos, descartados);
    }

    private boolean ehContinuacaoDeFrase(String linha, String anterior) {
        if (linha.endsWith(",")) {
            return true;
        }
        if (linha.equals(linha.toUpperCase())) {
            return false;
        }
        for (String fim : FIM_CORTADO) {
            if (anterior.endsWith(fim)) {
                return true;
            }
        }
        return false;
    }


    private boolean temCorpo(String bloco, String titulo) {
        if (bloco.length() <= titulo.length()) {
            return false;
        }
        String semTitulo = bloco.substring(titulo.length());
        if (semTitulo.trim().length() < CORPO_MINIMO) {
            return false;
        }
        for (String l : semTitulo.split("\n")) {
            if (l.trim().length() > PARAGRAFO_MINIMO) {
                return true;
            }
        }
        return false;
    }

    private static String iniciaisDasEspecies() {
        StringBuilder iniciais = new StringBuilder();
        for (String e : ESPECIES) {
            iniciais.append(e.charAt(0));
        }
        return iniciais.toString();
    }

    private String especieDaLinha(String linha) {
        if (linha.isEmpty() || INICIAIS.indexOf(Character.toUpperCase(linha.charAt(0))) < 0) {
            return null;
        }
        String s = Extrator.semAcento(linha.toLowerCase()).toUpperCase();
        for (String e : ESPECIES) {
            if (!s.startsWith(e)) {
                continue;
            }
            if (e.length() >= s.length()) {
                return e;
            }
            char depois = s.charAt(e.length());
            if (" Nº:-.".indexOf(depois) >= 0) {
                return e;
            }
        }
        return null;
    }

    private String numeroDoTitulo(String titulo) {
        StringBuilder num = new StringBuilder();
        boolean comecou = false;
        for (int i = 0; i < titulo.length(); i++) {
            char c = titulo.charAt(i);
            if (c >= '0' && c <= '9') {
                num.append(c);
                comecou = true;
            } else if (comecou && c != '.') {
                break;
            }
        }
        return num.toString();
    }
}
