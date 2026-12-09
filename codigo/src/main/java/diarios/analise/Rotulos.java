package diarios.analise;

import diarios.coleta.EstadoFonte;
import diarios.coleta.Municipio;
import diarios.modelo.Acao;
import diarios.modelo.Contrato;
import diarios.modelo.Decisao;
import diarios.modelo.TipoFato;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class Rotulos {

    public static final String SEM_NOME = "Nome não identificado";

    private static final Map<String, String> MUNICIPIOS = new HashMap<>();
    private static final Map<String, String> ESTADO_DO_MUNICIPIO = new HashMap<>();

    private static final String[][] ESTADOS = {
        {"AC", "Acre"}, {"AL", "Alagoas"}, {"AP", "Amapá"}, {"AM", "Amazonas"}, {"BA", "Bahia"},
        {"CE", "Ceará"}, {"DF", "Distrito Federal"}, {"ES", "Espírito Santo"}, {"GO", "Goiás"},
        {"MA", "Maranhão"}, {"MT", "Mato Grosso"}, {"MS", "Mato Grosso do Sul"}, {"MG", "Minas Gerais"},
        {"PA", "Pará"}, {"PB", "Paraíba"}, {"PR", "Paraná"}, {"PE", "Pernambuco"}, {"PI", "Piauí"},
        {"RJ", "Rio de Janeiro"}, {"RN", "Rio Grande do Norte"}, {"RS", "Rio Grande do Sul"},
        {"RO", "Rondônia"}, {"RR", "Roraima"}, {"SC", "Santa Catarina"}, {"SP", "São Paulo"},
        {"SE", "Sergipe"}, {"TO", "Tocantins"}
    };

    static {
        MUNICIPIOS.put("belo-horizonte", "Belo Horizonte");
        MUNICIPIOS.put("recife", "Recife");
        MUNICIPIOS.put("aracaju", "Aracaju");
        ESTADO_DO_MUNICIPIO.put("belo-horizonte", "MG");
        ESTADO_DO_MUNICIPIO.put("recife", "PE");
        ESTADO_DO_MUNICIPIO.put("aracaju", "SE");
    }

    private Rotulos() {
    }

    public static synchronized void conhecer(Iterable<EstadoFonte> fontes) {
        for (EstadoFonte f : fontes) {
            Municipio m = f.getMunicipio();
            MUNICIPIOS.put(m.getApelido(), m.getNome());
            ESTADO_DO_MUNICIPIO.put(m.getApelido(), m.getUf());
        }
    }

    public static synchronized String municipio(String apelido) {
        String nome = MUNICIPIOS.get(apelido);
        return nome != null ? nome : capitalizar(apelido.replace('-', ' '));
    }

    public static synchronized String uf(String apelido) {
        String uf = ESTADO_DO_MUNICIPIO.get(apelido);
        return uf != null ? uf : "??";
    }

    public static String estado(String uf) {
        for (String[] e : ESTADOS) {
            if (e[0].equals(uf)) {
                return e[1];
            }
        }
        return "Estado não identificado";
    }

    public static String[] siglas() {
        String[] s = new String[ESTADOS.length];
        for (int i = 0; i < s.length; i++) {
            s[i] = ESTADOS[i][0];
        }
        return s;
    }

    public static String data(String iso) {
        if (iso == null || iso.length() < 10 || iso.charAt(4) != '-' || iso.charAt(7) != '-') {
            return iso == null ? "" : iso;
        }
        return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4);
    }

    public static String dataHora(String texto) {
        if (texto == null || texto.length() < 16) {
            return data(texto);
        }
        return data(texto.substring(0, 10)) + " às " + texto.substring(11, 16);
    }

    public static String reaisCurto(BigDecimal v) {
        Locale br = Locale.forLanguageTag("pt-BR");
        if (v.compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
            return "R$ " + String.format(br, "%.1f", v.movePointLeft(6)) + " mi";
        }
        if (v.compareTo(BigDecimal.valueOf(10_000)) >= 0) {
            return "R$ " + String.format(br, "%.0f", v.movePointLeft(3)) + " mil";
        }
        return Contrato.formatarReal(v);
    }

    public static String plural(int n, String um, String varios) {
        return n + " " + (n == 1 ? um : varios);
    }

    public static String empresa(String nomeLido) {
        if (nomeLido == null || nomeLido.isBlank() || nomeLido.startsWith("(nao")) {
            return SEM_NOME;
        }
        return nomeLido;
    }

    public static String situacao(Decisao d) {
        return switch (d) {
            case ACEITO -> "Confiável";
            case DUVIDOSO -> "Conferir";
            case REJEITADO -> "Descartado";
        };
    }

    public static String explicacao(Decisao d) {
        return switch (d) {
            case ACEITO -> "O programa encontrou dados suficientes para confiar na leitura.";
            case DUVIDOSO -> "Faltam dados: vale conferir no texto original antes de usar.";
            case REJEITADO -> "Texto curto ou incompleto demais para ser aproveitado.";
        };
    }

    public static String assunto(String assunto) {
        return switch (assunto) {
            case Assunto.CONTRATACAO -> "Contratação";
            case Assunto.PESSOAL -> "Pessoal";
            case Assunto.NORMA -> "Norma";
            case Assunto.ORCAMENTO -> "Orçamento";
            case Assunto.LICITACAO -> "Licitação";
            case Assunto.NOTIFICACAO -> "Multa ou aviso";
            default -> "Outro";
        };
    }

    public static String tipoDeAto(String especie) {
        String s = especie.toLowerCase().replace('-', ' ');
        s = switch (s) {
            case "resolucao" -> "resolução";
            case "instrucao normativa" -> "instrução normativa";
            case "deliberacao" -> "deliberação";
            case "retificacao" -> "retificação";
            case "ordem de servico" -> "ordem de serviço";
            default -> s;
        };
        return capitalizar(s);
    }

    public static String acao(Acao a) {
        return switch (a) {
            case ALTERA -> "altera";
            case REVOGA -> "revoga";
            case PRORROGA -> "prorroga";
            case CITA -> "cita";
        };
    }

    public static String norma(String chave) {
        int sep = chave.indexOf(':');
        if (sep < 0) {
            return chave;
        }
        return tipoDeAto(chave.substring(0, sep)) + " nº " + chave.substring(sep + 1);
    }

    public static String ato(String identidade) {
        String[] p = identidade.split(":");
        if (p.length < 4) {
            return identidade;
        }
        String data = p[3].length() > 10 ? p[3].substring(0, 10) : p[3];
        String numero = p[2].startsWith("s-num") ? " sem número" : " nº " + p[2];
        return tipoDeAto(p[1]) + numero + " · " + municipio(p[0]) + ", " + data(data);
    }

    public static String tipoDeFato(TipoFato t) {
        return switch (t) {
            case DATA -> "Datas";
            case VALOR -> "Valores";
            case CNPJ -> "CNPJs";
            case PROCESSO -> "Processos";
            case REFERENCIA -> "Normas citadas";
        };
    }

    public static String statusDaFonte(String status) {
        return switch (status) {
            case EstadoFonte.COM_DADO -> "Com diários";
            case EstadoFonte.SEM_EDICAO -> "Sem edição no período";
            case EstadoFonte.SO_PDF -> "Só PDF escaneado";
            case EstadoFonte.FALHOU -> "Falhou";
            default -> "Ainda não buscado";
        };
    }

    public static String motivoDaFalha(String motivo) {
        if (motivo.contains("HTTP 5")) {
            return "Site fora do ar; tente depois";
        }
        if (motivo.contains("HTTP 429")) {
            return "Muitos pedidos seguidos. Espere alguns minutos.";
        }
        if (motivo.equals("vista na descoberta")) {
            return "Encontrado ao procurar municípios.";
        }
        return motivo;
    }

    private static String capitalizar(String texto) {
        StringBuilder s = new StringBuilder();
        for (String palavra : texto.split(" ")) {
            if (palavra.isEmpty()) {
                continue;
            }
            if (s.length() > 0) {
                s.append(' ');
            }
            if (palavra.equals("de") || palavra.equals("do") || palavra.equals("da")) {
                s.append(palavra);
            } else {
                s.append(Character.toUpperCase(palavra.charAt(0))).append(palavra.substring(1));
            }
        }
        return s.toString();
    }
}
