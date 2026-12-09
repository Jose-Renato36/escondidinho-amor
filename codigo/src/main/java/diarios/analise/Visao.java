package diarios.analise;

import diarios.modelo.Ato;
import diarios.modelo.Diario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * O recorte escolhido pela pessoa (estado, municipio, periodo): os diarios que entram e os
 * numeros calculados so com eles. Nao rele nenhum arquivo; filtra o que ja foi processado.
 */
public final class Visao {

    private final List<Diario> diarios = new ArrayList<>();
    private final Cobertura cobertura = new Cobertura();
    private final PainelContratos painel;
    private final GrafoNormas grafo;
    private final Interpretacao interpretacao = new Interpretacao();

    /**
     * @param uf        sigla do estado, ou null para todos
     * @param municipio apelido do municipio ("belo-horizonte"), ou null para todos
     */
    public Visao(List<Diario> todos, PainelContratos painelCompleto, GrafoNormas grafoCompleto,
                 String uf, String municipio, Periodo periodo) {
        Set<String> atos = new HashSet<>();
        for (Diario d : todos) {
            if ((uf != null && !uf.equals(Rotulos.uf(d.getMunicipio())))
                    || (municipio != null && !municipio.equals(d.getMunicipio()))
                    || !periodo.contem(d.getData())) {
                continue;
            }
            diarios.add(d);
            if (d.isUtilizavel()) {
                cobertura.registrarProcessado(d);
            } else {
                cobertura.registrarRecusa(d.getArquivo(), d.getMotivoRecusa(), d.getEvidenciaRecusa());
            }
            for (Ato a : d.getAtos()) {
                atos.add(a.getIdentidade());
            }
        }
        painel = painelCompleto.recortar(atos);
        grafo = grafoCompleto.recortar(atos);
        if (!diarios.isEmpty()) {
            interpretacao.interpretar(diarios, cobertura, painel, grafo);
        }
    }

    public List<Diario> getDiarios()           { return Collections.unmodifiableList(diarios); }
    public Cobertura getCobertura()            { return cobertura; }
    public PainelContratos getPainel()         { return painel; }
    public GrafoNormas getGrafo()              { return grafo; }
    public Interpretacao getInterpretacao()    { return interpretacao; }
}
