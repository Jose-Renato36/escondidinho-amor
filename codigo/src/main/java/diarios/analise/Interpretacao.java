package diarios.analise;

import diarios.modelo.Acao;
import diarios.modelo.Achado;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.modelo.Relacao;
import java.util.ArrayList;

public class Interpretacao {

    private static final int CONCENTRACAO_ALTA = 60;
    private static final int UM_SO_CONTRATO_ALTO = 30;
    private static final int REPETICAO_MINIMA = 3;
    private static final int SEM_PROCESSO_ALTO = 30;
    private static final int DUVIDA_ALTA = 25;

    private final ArrayList<Achado> achados = new ArrayList<>();
    private String resumo = "";

    public void limpar() {
        achados.clear();
        resumo = "";
    }

    public void interpretar(ArrayList<Diario> diarios, Cobertura cobertura,
                            PainelContratos painel, GrafoNormas grafo) {
        limpar();
        montarResumo(diarios, painel, grafo);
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

    private void montarResumo(ArrayList<Diario> diarios, PainelContratos painel,
                              GrafoNormas grafo) {
        int atos = 0;
        String periodo = periodoDe(diarios);
        ArrayList<String> municipios = new ArrayList<>();

        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            atos += d.getAtos().size();
            if (!municipios.contains(d.getMunicipio())) {
                municipios.add(d.getMunicipio());
            }
        }
        if (atos == 0) {
            resumo = "Nenhum ato pôde ser lido no período.";
            return;
        }

        int contratacoes = painel.getContratos().size();
        int atosDeContrato = contarAtosDoAssunto(diarios, Assunto.CONTRATACAO);
        int operacoes = grafo.doTipo(Acao.ALTERA).size()
                + grafo.doTipo(Acao.REVOGA).size()
                + grafo.doTipo(Acao.PRORROGA).size();
        int normasAtingidas = grafo.maisAlteradas().size();

        StringBuilder s = new StringBuilder();
        s.append(periodo.contains(" a ") ? "De " : "Em ").append(periodo).append(", ");
        if (municipios.size() == 1) {
            s.append(Rotulos.municipio(municipios.get(0))).append(" publicou ");
        } else {
            s.append(municipios.size()).append(" municípios publicaram ");
        }
        s.append(atos).append(" atos. ");

        if (contratacoes > 0) {
            s.append("Em ").append(atosDeContrato)
             .append(" deles há ")
             .append(contratacoes).append(contratacoes == 1 ? " contratação" : " contratações")
             .append(", somando ").append(Contrato.formatarReal(painel.total())).append(". ");
        }
        if (operacoes > 0) {
            s.append(operacoes).append(operacoes == 1 ? " mudança atinge " : " mudanças atingem ")
             .append(normasAtingidas)
             .append(normasAtingidas == 1 ? " norma anterior. " : " normas anteriores. ");
        } else {
            s.append("Nenhuma norma anterior foi alterada. ");
        }
        resumo = s.toString().trim();
    }

    private void perfilDoDiario(ArrayList<Diario> diarios) {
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

    private void concentracaoDeGasto(PainelContratos painel) {
        ArrayList<Fornecedor> ranking = painel.ranking();
        double total = painel.total();
        if (ranking.size() < 3 || total <= 0) {
            return;
        }

        double top3 = 0;
        StringBuilder nomes = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            top3 += ranking.get(i).getTotal();
            nomes.append(i > 0 ? ", " : "").append(Rotulos.empresa(ranking.get(i).getNome()));
        }
        int pct = (int) Math.round(top3 * 100 / total);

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
        ArrayList<Contrato> contratos = painel.getContratos();
        double total = painel.total();
        if (contratos.isEmpty() || total <= 0) {
            return;
        }

        Contrato maior = contratos.get(0);
        for (Contrato c : contratos) {
            if (c.getValor() > maior.getValor()) {
                maior = c;
            }
        }
        int pct = (int) Math.round(maior.getValor() * 100 / total);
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
        ArrayList<Fornecedor> repetidos = painel.repeticoes(REPETICAO_MINIMA);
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
        ArrayList<Contrato> contratos = painel.getContratos();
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
        ArrayList<String[]> mexidas = grafo.maisAlteradas();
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

    private void oQueNaoFoiEntendido(ArrayList<Diario> diarios, Cobertura cobertura) {
        if (cobertura.getTotalAtos() == 0) {
            return;
        }
        int pct = cobertura.getDuvidosos() * 100 / cobertura.getTotalAtos();
        if (pct < DUVIDA_ALTA) {
            return;
        }

        ArrayList<String> motivos = new ArrayList<>();
        ArrayList<Integer> vezes = new ArrayList<>();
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

    private int contarAtosDoAssunto(ArrayList<Diario> diarios, String assunto) {
        int n = 0;
        for (Diario d : diarios) {
            if (!d.isUtilizavel()) {
                continue;
            }
            for (Ato a : d.getAtos()) {
                if (Assunto.de(a).equals(assunto)) {
                    n++;
                }
            }
        }
        return n;
    }

    private String resumirMotivo(String motivo) {
        int parenteses = motivo.indexOf('(');
        return parenteses > 0 ? motivo.substring(0, parenteses).trim() : motivo;
    }

    private String periodoDe(ArrayList<Diario> diarios) {
        String menor = null;
        String maior = null;
        for (Diario d : diarios) {
            if (menor == null || d.getData().compareTo(menor) < 0) {
                menor = d.getData();
            }
            if (maior == null || d.getData().compareTo(maior) > 0) {
                maior = d.getData();
            }
        }
        if (menor == null) {
            return "período vazio";
        }
        return menor.equals(maior) ? Rotulos.data(menor) : Rotulos.data(menor) + " a " + Rotulos.data(maior);
    }


    public String getResumo() {
        return resumo;
    }

    public ArrayList<Achado> getAchados() {
        return achados;
    }

    public ArrayList<Achado> doNivel(String nivel) {
        ArrayList<Achado> lista = new ArrayList<>();
        for (Achado a : achados) {
            if (a.getNivel().equals(nivel)) {
                lista.add(a);
            }
        }
        return lista;
    }
}
