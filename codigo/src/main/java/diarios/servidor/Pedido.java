package diarios.servidor;

import diarios.Aplicacao;
import diarios.analise.Periodo;
import diarios.analise.Rotulos;
import diarios.analise.Visao;
import diarios.modelo.Diario;
import java.util.ArrayList;

/**
 * Um pedido do navegador: os parametros do endereco e o recorte (estado, municipio, periodo)
 * que eles descrevem. O filtro mora no endereco, entao voltar, recarregar e copiar o link funcionam.
 */
class Pedido {

    private final String consulta;

    final String uf;                       // "" = todos
    final String municipio;                // "" = todos
    final Periodo.Tipo tipo;
    final Periodo periodo;
    final ArrayList<Periodo> periodos;     // os que tem diario, do mais novo para o mais antigo
    final ArrayList<String> municipios;    // os do estado escolhido que tem diario
    final Visao visao;

    Pedido(String consulta, Aplicacao app) {
        this.consulta = consulta == null ? "" : consulta;
        String sigla = p("uf");
        this.uf = sigla.matches("[A-Z]{2}") ? sigla : "";
        this.tipo = tipoDe(p("tipo"));

        municipios = new ArrayList<>();
        for (Diario d : app.getDiarios()) {
            if ((uf.isEmpty() || uf.equals(Rotulos.uf(d.getMunicipio()))) && !municipios.contains(d.getMunicipio())) {
                municipios.add(d.getMunicipio());
            }
        }
        this.municipio = municipios.contains(p("mun")) ? p("mun") : "";

        ArrayList<String> datas = new ArrayList<>();
        for (Diario d : app.getDiarios()) {
            if (municipios.contains(d.getMunicipio()) && (municipio.isEmpty() || municipio.equals(d.getMunicipio()))) {
                datas.add(d.getData());
            }
        }
        periodos = tipo == Periodo.Tipo.TUDO ? new ArrayList<>() : Periodo.disponiveis(tipo, datas);
        Periodo escolhido = periodos.isEmpty() ? Periodo.tudo() : periodos.get(0);
        for (Periodo candidato : periodos) {
            if (candidato.getDe().equals(p("p"))) {
                escolhido = candidato;
            }
        }
        periodo = escolhido;
        visao = new Visao(app.getDiarios(), app.getPainel(), app.getGrafo(),
                uf.isEmpty() ? null : uf, municipio.isEmpty() ? null : municipio, periodo);
    }

    private static Periodo.Tipo tipoDe(String texto) {
        return switch (texto) {
            case "dia" -> Periodo.Tipo.DIA;
            case "semana" -> Periodo.Tipo.SEMANA;
            case "mes" -> Periodo.Tipo.MES;
            default -> Periodo.Tipo.TUDO;
        };
    }

    static String nome(Periodo.Tipo t) {
        return switch (t) {
            case DIA -> "dia";
            case SEMANA -> "semana";
            case MES -> "mes";
            case TUDO -> "";
        };
    }

    String p(String chave) {
        return Formulario.parametro(consulta, chave);
    }

    boolean temFiltro() {
        return !uf.isEmpty() || !municipio.isEmpty() || tipo != Periodo.Tipo.TUDO;
    }

    /** Os parametros do filtro atual, para levar de uma pagina a outra. */
    private ArrayList<String> filtro() {
        ArrayList<String> pares = new ArrayList<>();
        juntar(pares, "uf", uf);
        juntar(pares, "mun", municipio);
        juntar(pares, "tipo", nome(tipo));
        if (tipo != Periodo.Tipo.TUDO && !periodos.isEmpty()) {
            juntar(pares, "p", periodo.getDe());
        }
        return pares;
    }

    private static void juntar(ArrayList<String> pares, String chave, String valor) {
        if (valor != null && !valor.isEmpty()) {
            pares.add(chave + "=" + Formulario.codificar(valor));
        }
    }

    /** Endereco de uma pagina mantendo o filtro. Extras vem em pares: chave, valor, chave, valor... */
    String url(String caminho, String... extras) {
        ArrayList<String> pares = filtro();
        for (int i = 0; i + 1 < extras.length; i += 2) {
            juntar(pares, extras[i], extras[i + 1]);
        }
        return pares.isEmpty() ? caminho : caminho + "?" + String.join("&", pares);
    }

    /** Endereco com o filtro trocado: o que nao for dito continua como esta. */
    String urlComFiltro(String caminho, String novaUf, String novoMunicipio, String novoTipo, String novoInicio) {
        ArrayList<String> pares = new ArrayList<>();
        juntar(pares, "uf", novaUf);
        juntar(pares, "mun", novoMunicipio);
        juntar(pares, "tipo", novoTipo);
        juntar(pares, "p", novoInicio);
        return pares.isEmpty() ? caminho : caminho + "?" + String.join("&", pares);
    }

    /** O filtro como campos escondidos, para formularios de busca. */
    String escondidos() {
        StringBuilder s = new StringBuilder();
        s.append(Html.escondido("uf", uf)).append(Html.escondido("mun", municipio))
         .append(Html.escondido("tipo", nome(tipo)));
        if (tipo != Periodo.Tipo.TUDO && !periodos.isEmpty()) {
            s.append(Html.escondido("p", periodo.getDe()));
        }
        return s.toString();
    }
}
