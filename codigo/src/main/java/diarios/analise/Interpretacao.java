package diarios.analise;

import diarios.modelo.Achado;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Interpretacao {

    private static final int CONCENTRACAO_ALTA = 60;
    private static final int UM_SO_CONTRATO_ALTO = 30;
    private static final int REPETICAO_MINIMA = 3;
    private static final int SEM_PROCESSO_ALTO = 30;
    private static final int DUVIDA_ALTA = 25;

    private final List<Achado> achados = new ArrayList<>();

    public void limpar() {
        achados.clear();
    }

    public void interpretar(List<Diario> diarios, Cobertura cobertura,
                            PainelContratos painel, GrafoNormas grafo) {
        limpar();
        perfilDoDiario(diarios);
        concentracaoDeGasto(painel);
        contratoDominante(painel);
        fornecedorRepetido(painel);
        rastreabilidade(painel);
        papeisSeparados(painel);
        normasDesatualizadas(grafo);
        buracosDeCobertura(cobertura);
        oQueNaoFoiEntendido(diarios, cobertura);
    }

    private void perfilDoDiario(List<Diario> diarios) {
        int total = 0;
        int contratacao = 0;
        int pessoal = 0;
        int norma = 0;
        int licitacao = 0;
        int orcamento = 0;

        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            for (Ato a : d.getAtos()) {
                total++;
                String assunto = Assunto.de(a);
                if (assunto.equals(Assunto.CONTRATACAO)) {
                    contratacao++;
                } else if (assunto.equals(Assunto.PESSOAL)) {
                    pessoal++;
                } else if (assunto.equals(Assunto.NORMA)) {
                    norma++;
                } else if (assunto.equals(Assunto.LICITACAO)) {
                    licitacao++;
                } else if (assunto.equals(Assunto.ORCAMENTO)) {
                    orcamento++;
                }
            }
        }
        if (total == 0) {
            return;
        }

        int gastoPct = (contratacao + licitacao) * 100 / total;
        int normaPct = norma * 100 / total;
        String tipo = gastoPct > normaPct * 3
                ? "mais sobre execução de gastos do que sobre leis"
                : "um período com peso legislativo relevante";

        achados.add(new Achado(Achado.LEITURA,
                "Do que tratam as publicações",
                "É " + tipo + ": " + gastoPct + "% dos atos tratam de gastar dinheiro "
                + "(contrato ou licitação) e " + normaPct + "% mudam alguma norma.",
                "De " + total + " atos: " + contratacao + " de contratação, " + licitacao
                + " de licitação, " + pessoal + " de pessoal, " + norma + " normas e "
                + orcamento + " de orçamento."));
    }

    private static int porcentagem(BigDecimal parte, BigDecimal total) {
        return parte.multiply(BigDecimal.valueOf(100)).divide(total, 0, RoundingMode.HALF_UP).intValue();
    }

    private void concentracaoDeGasto(PainelContratos painel) {
        List<Fornecedor> ranking = painel.ranking();
        BigDecimal total = painel.total();
        if (ranking.size() < 3 || total.signum() <= 0) {
            return;
        }

        BigDecimal top3 = BigDecimal.ZERO;
        StringBuilder nomes = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            top3 = top3.add(ranking.get(i).getTotal());
            nomes.append(i > 0 ? ", " : "").append(Rotulos.empresa(ranking.get(i).getNome()));
        }
        int pct = porcentagem(top3, total);

        String leitura = pct >= CONCENTRACAO_ALTA
                ? "O gasto está concentrado: três empresas ficam com a maior parte do "
                  + "valor e as outras " + (ranking.size() - 3) + " dividem o resto."
                : "O gasto está distribuído entre " + ranking.size()
                  + " empresas: nenhum trio domina o valor.";

        achados.add(new Achado(pct >= CONCENTRACAO_ALTA ? Achado.ATENCAO : Achado.LEITURA,
                "Concentração do gasto",
                leitura + " As três maiores somam " + pct + "% do total.",
                nomes + ": " + Contrato.formatarReal(top3) + " de "
                + Contrato.formatarReal(total) + "."));
    }

    private void contratoDominante(PainelContratos painel) {
        List<Contrato> contratos = painel.getContratos();
        BigDecimal total = painel.total();
        if (contratos.isEmpty() || total.signum() <= 0) {
            return;
        }

        Contrato maior = contratos.get(0);
        for (Contrato c : contratos) {
            if (c.getValor().compareTo(maior.getValor()) > 0) {
                maior = c;
            }
        }
        int pct = porcentagem(maior.getValor(), total);
        if (pct < UM_SO_CONTRATO_ALTO) {
            return;
        }

        achados.add(new Achado(Achado.ATENCAO,
                "Um contrato se destaca",
                "Um único contrato responde por " + pct + "% de tudo que foi contratado "
                + "no período, entre " + contratos.size() + " contratações.",
                Rotulos.empresa(maior.getContratada()) + " (" + maior.getCnpj() + "): "
                + Contrato.formatarReal(maior.getValor()) + "."));
    }

    private void fornecedorRepetido(PainelContratos painel) {
        List<Fornecedor> repetidos = painel.repeticoes(REPETICAO_MINIMA);
        if (repetidos.isEmpty()) {
            return;
        }

        StringBuilder lista = new StringBuilder();
        for (Fornecedor r : repetidos) {
            lista.append(lista.length() > 0 ? "; " : "").append(Rotulos.empresa(r.getNome()))
                 .append(" (").append(r.getContratos()).append(" contratos)");
        }

        achados.add(new Achado(Achado.ATENCAO,
                "Fornecedor que se repete",
                repetidos.size() + (repetidos.size() == 1 ? " fornecedor aparece" : " fornecedores aparecem")
                + " em três ou mais contratos do mesmo período. Isso tem explicação "
                + "legítima (ata de registro de preços, fornecedor único de um insumo) "
                + "e não é acusação: é um lugar onde vale olhar o processo original.",
                lista.toString()));
    }

    private void rastreabilidade(PainelContratos painel) {
        List<Contrato> contratos = painel.getContratos();
        if (contratos.isEmpty()) {
            return;
        }
        int semProcesso = 0;
        for (Contrato c : contratos) {
            if (c.getProcesso().equals("-")) {
                semProcesso++;
            }
        }
        int pct = semProcesso * 100 / contratos.size();
        if (pct < SEM_PROCESSO_ALTO) {
            return;
        }

        achados.add(new Achado(Achado.LIMITE,
                "Contratos sem número de processo",
                pct + "% das contratações não têm número de processo identificado. Sem "
                + "ele é difícil ligar o contrato à licitação que o originou.",
                semProcesso + " de " + contratos.size() + " contratações."));
    }

    private void papeisSeparados(PainelContratos painel) {
        int prefeitura = painel.contarDescartadosDoPapel(PainelContratos.LADO_MUNICIPIO);
        int notificados = painel.contarDescartadosDoPapel(PainelContratos.NOTIFICADO);
        if (prefeitura + notificados == 0) {
            return;
        }

        achados.add(new Achado(Achado.LIMITE,
                "Multas não entram no total",
                (prefeitura + notificados) + " CNPJs apareciam perto de um valor, mas não "
                + "são contratações: " + prefeitura + " são do próprio órgão municipal e "
                + notificados + " são de empresas multadas ou notificadas.",
                "O programa decide pela palavra escrita antes do CNPJ, como "
                + "\"notificado\" ou \"contratada\"."));
    }

    private void normasDesatualizadas(GrafoNormas grafo) {
        List<String[]> mexidas = grafo.maisAlteradas();
        if (mexidas.isEmpty()) {
            return;
        }

        StringBuilder lista = new StringBuilder();
        int mostrar = Math.min(5, mexidas.size());
        for (int i = 0; i < mostrar; i++) {
            lista.append(lista.length() > 0 ? "; " : "")
                 .append(Rotulos.norma(mexidas.get(i)[0]));
        }

        achados.add(new Achado(Achado.LEITURA,
                "Normas que mudaram",
                mexidas.size() + (mexidas.size() == 1
                        ? " norma anterior foi alterada, revogada ou prorrogada"
                        : " normas anteriores foram alteradas, revogadas ou prorrogadas")
                + " neste período. Quem usa a versão antiga pode estar desatualizado.",
                lista + "."));
    }

    private void buracosDeCobertura(Cobertura cobertura) {
        if (cobertura.getRecusados() == 0) {
            return;
        }
        int pct = cobertura.getRecusados() * 100 / cobertura.getLidos();

        achados.add(new Achado(Achado.LIMITE,
                "Diários que não deu para ler",
                pct + "% dos diários não puderam ser lidos porque são PDFs escaneados, sem "
                + "texto. Houve publicação nesses dias; o programa só não consegue lê-la.",
                cobertura.getRecusados() + " de " + cobertura.getLidos() + " diários."));
    }

    private void oQueNaoFoiEntendido(List<Diario> diarios, Cobertura cobertura) {
        if (cobertura.getTotalAtos() == 0) {
            return;
        }
        int pct = cobertura.getDuvidosos() * 100 / cobertura.getTotalAtos();
        if (pct < DUVIDA_ALTA) {
            return;
        }

        List<String> motivos = new ArrayList<>();
        List<Integer> vezes = new ArrayList<>();
        for (Diario d : diarios) {
            for (Ato a : d.getAtos()) {
                if (a.getDecisao() != Decisao.DUVIDOSO) {
                    continue;
                }
                String motivo = resumirMotivo(a.getMotivo());
                int i = motivos.indexOf(motivo);
                if (i < 0) {
                    motivos.add(motivo);
                    vezes.add(1);
                } else {
                    vezes.set(i, vezes.get(i) + 1);
                }
            }
        }

        StringBuilder lista = new StringBuilder();
        for (int i = 0; i < motivos.size(); i++) {
            lista.append(lista.length() > 0 ? "; " : "")
                 .append(vezes.get(i)).append(" com ").append(motivos.get(i));
        }

        achados.add(new Achado(Achado.LIMITE,
                "Atos que vale conferir",
                pct + "% dos atos ficaram marcados como \"Conferir\": o programa leu, mas "
                + "faltaram dados para confiar. Cada um mostra o motivo.",
                lista + "."));
    }

    private String resumirMotivo(String motivo) {
        int parenteses = motivo.indexOf('(');
        return parenteses > 0 ? motivo.substring(0, parenteses).trim() : motivo;
    }


    public List<Achado> getAchados() {
        return Collections.unmodifiableList(achados);
    }
}
