package diarios.servidor;

import diarios.analise.Fornecedor;
import diarios.analise.Rotulos;
import diarios.analise.SinaisDaEmpresa;
import diarios.empresas.Cnpj;
import diarios.empresas.Empresa;
import diarios.extratores.Extrator;
import diarios.modelo.Achado;
import diarios.modelo.Contrato;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Empresas contratadas; ao lado, a ficha da Receita, os sinais de atencao e os contratos. */
class PaginaEmpresas implements Pagina {

    private final Contexto contexto;

    PaginaEmpresas(Contexto contexto) {
        this.contexto = contexto;
    }

    @Override
    public String caminho() {
        return "/empresas";
    }

    @Override
    public String titulo() {
        return "Empresas";
    }

    @Override
    public String descricao() {
        return "Quem recebeu contratos, quanto somou, e o que vale a pena olhar com atenção.";
    }

    @Override
    public String icone() {
        return "M2 15 V2 H9 V6 H14 V15 Z M4 4 H7 V5.5 H4 Z M4 7.5 H7 V9 H4 Z M4 11 H7 V12.5 H4 Z "
                + "M10.5 8 H12.5 V9.5 H10.5 Z M10.5 11 H12.5 V12.5 H10.5 Z";
    }

    /** Os CNPJs validos do recorte que ainda nao foram consultados na Receita. */
    List<String> semFicha(Pedido p) {
        List<String> faltam = new ArrayList<>();
        for (Fornecedor f : p.visao.getPainel().ranking()) {
            if (Cnpj.valido(f.getCnpj()) && contexto.ficha(f.getCnpj()) == null) {
                faltam.add(f.getCnpj());
            }
        }
        return faltam;
    }

    @Override
    public String montar(Pedido p) {
        SinaisDaEmpresa regras = new SinaisDaEmpresa();
        String palavra = Extrator.semAcento(p.p("q").toLowerCase());
        String digitos = Cnpj.somenteDigitos(palavra);
        boolean soAlerta = p.p("alerta").equals("sim");
        List<Fornecedor> lista = new ArrayList<>();
        Fornecedor escolhido = null;
        for (Fornecedor f : p.visao.getPainel().ranking()) {
            String nome = Extrator.semAcento(contexto.nomeDaEmpresa(f.getCnpj(), f.getNome()).toLowerCase());
            boolean combina = palavra.isEmpty() || nome.contains(palavra)
                    || (digitos.length() >= 4 && Cnpj.somenteDigitos(f.getCnpj()).contains(digitos));
            if (combina && (!soAlerta || !regras.avaliar(f, contexto.ficha(f.getCnpj())).isEmpty())) {
                lista.add(f);
            }
            if (f.getCnpj().equals(p.p("cnpj"))) {
                escolhido = f;
            }
        }
        if (escolhido == null && !lista.isEmpty()) {
            escolhido = lista.get(0);
        }

        StringBuilder h = new StringBuilder("<div class=\"mestre\"><section class=\"lista\">");
        h.append(Html.busca(caminho(), p.escondidos(), p.p("q"), "Buscar por nome ou CNPJ",
                "<label class=\"marcar\"><input type=\"checkbox\" name=\"alerta\" value=\"sim\" data-envia"
                        + (soAlerta ? " checked" : "") + "> Só com sinais de atenção</label>"));
        int faltam = semFicha(p).size();
        h.append("<form method=\"post\" action=\"/empresas/consultar-todas\">")
         .append(Html.escondido("volta", p.url(caminho()))).append("<button class=\"botao\"")
         .append(faltam == 0 || !contexto.getConsultando().isEmpty() ? " disabled" : "").append('>')
         .append(faltam == 0 ? "Todas já consultadas" : "Consultar todas (" + faltam + ") na Receita")
         .append("</button></form>");
        if (lista.isEmpty()) {
            h.append(Html.vazio("Nenhuma empresa encontrada", "Mude a busca, o filtro de sinais ou o filtro do alto.",
                    Html.botao("Limpar busca", p.url(caminho()), false)));
        } else {
            h.append("<table><thead><tr><th>Empresa</th><th class=\"direita\">Total contratado</th><th>Sinais</th>")
             .append("</tr></thead><tbody>");
            for (Fornecedor f : lista) {
                int sinais = regras.avaliar(f, contexto.ficha(f.getCnpj())).size();
                h.append(f == escolhido ? "<tr class=\"escolhido\">" : "<tr>").append("<td><a href=\"")
                 .append(Html.esc(p.url(caminho(), "q", p.p("q"), "alerta", p.p("alerta"), "cnpj", f.getCnpj())
                         + "#detalhe"))
                 .append("\"><strong>").append(Html.esc(contexto.nomeDaEmpresa(f.getCnpj(), f.getNome())))
                 .append("</strong></a><span class=\"sub pequeno\">CNPJ ").append(Html.esc(f.getCnpj()))
                 .append(Cnpj.valido(f.getCnpj()) ? "" : " · número inválido")
                 .append("</span></td><td class=\"direita numero-celula\">").append(f.getTotalFormatado())
                 .append("</td><td>").append(sinais == 0 ? "–" : Html.chip(Rotulos.plural(sinais, "sinal", "sinais"), "aviso"))
                 .append("</td></tr>");
            }
            h.append("</tbody></table>");
        }
        h.append("</section><aside class=\"detalhe\" id=\"detalhe\">");
        if (escolhido == null) {
            h.append(Html.vazio("Escolha uma empresa", "A ficha, os contratos e os sinais aparecem aqui.", ""));
        } else {
            ficha(h, p, escolhido);
        }
        return h.append("</aside></div>").toString();
    }

    private void ficha(StringBuilder h, Pedido p, Fornecedor f) {
        Empresa e = contexto.ficha(f.getCnpj());
        h.append("<h2>").append(Html.esc(contexto.nomeDaEmpresa(f.getCnpj(), f.getNome())))
         .append("</h2><div class=\"valor-grande\">").append(f.getTotalFormatado()).append("</div><p class=\"sub\">em ")
         .append(Rotulos.plural(f.getContratos(), "contratação", "contratações")).append(" desde ")
         .append(Rotulos.data(f.getPrimeiraData())).append("</p><div class=\"acoes\">")
         .append(Cnpj.valido(f.getCnpj()) ? Html.chip("CNPJ " + f.getCnpj(), "neutro")
                 : Html.chip("CNPJ inválido: " + f.getCnpj(), "ruim"));
        if (e != null && !e.getSituacao().isEmpty()) {
            h.append(Html.chip("Empresa " + e.getSituacao().toLowerCase(), e.isAtiva() ? "ok" : "ruim"));
        }
        h.append("</div>");
        if (!p.p("erro").isEmpty()) {
            h.append("<div class=\"cartao borda-ruim\">Não foi possível consultar. Verifique a internet e tente ")
             .append("de novo. Detalhe: ").append(Html.esc(p.p("erro"))).append("</div>");
        }
        receita(h, p, f, e);

        h.append("<h3>Sinais de atenção</h3><p class=\"sub\">Sinal não é acusação: é um lugar onde vale olhar. ")
         .append("Cada um diz o que não prova.</p>");
        List<Achado> sinais = new SinaisDaEmpresa().avaliar(f, e);
        if (sinais.isEmpty()) {
            h.append("<p>Nenhum sinal pelas regras atuais.")
             .append(e == null ? " Consulte a Receita para aplicar todas as regras." : "").append("</p>");
        }
        for (Achado a : sinais) {
            h.append("<article class=\"cartao ").append(Achado.ATENCAO.equals(a.getNivel()) ? "borda-aviso" : "borda-ok")
             .append("\"><strong>").append(Html.esc(a.getTitulo())).append("</strong><p>")
             .append(Html.esc(a.getFrase())).append("</p><p class=\"sub\">").append(Html.esc(a.getEvidencia()))
             .append("</p></article>");
        }

        h.append("<div class=\"cartao\"><h3>Contratos desta empresa</h3><ul class=\"simples\">");
        for (Contrato c : p.visao.getPainel().getContratos()) {
            if (c.getCnpj().equals(f.getCnpj())) {
                h.append("<li><a href=\"").append(Html.esc(p.url("/contratos", "c", PaginaContratos.chave(c))))
                 .append("\">").append(Rotulos.data(c.getData())).append("  ·  ")
                 .append(Html.esc(Rotulos.municipio(c.getMunicipio()))).append("  ·  ")
                 .append(Contrato.formatarReal(c.getValor())).append(" →</a></li>");
            }
        }
        h.append("</ul></div>");
    }

    private void receita(StringBuilder h, Pedido p, Fornecedor f, Empresa e) {
        h.append("<div class=\"cartao\"><h3>Dados da Receita Federal</h3>");
        if (e == null && !Cnpj.valido(f.getCnpj())) {
            h.append("<p class=\"sub\">Este CNPJ tem os dígitos errados no diário, então não dá para consultá-lo.</p>");
        } else if (e == null) {
            h.append("<p class=\"sub\">Nome oficial, situação, data de abertura, atividade e capital social. ")
             .append("Usa a internet uma única vez.</p><form method=\"post\" action=\"/empresa/consultar\">")
             .append(Html.escondido("cnpj", f.getCnpj()))
             .append(Html.escondido("volta", p.url(caminho(), "cnpj", f.getCnpj())))
             .append("<button class=\"botao principal\">Consultar na Receita</button></form>");
        } else {
            h.append("<dl>").append(Html.dado("Nome fantasia", e.getNomeFantasia()))
             .append(Html.dado("Aberta em", abertura(e))).append(Html.dado("Atividade", e.getAtividade()))
             .append(Html.dado("Porte", e.getPorte()))
             .append(Html.dado("Município", (e.getMunicipio() + " " + e.getUf()).trim()))
             .append(Html.dado("Capital social", e.getCapitalSocial().signum() > 0 ? Contrato.formatarReal(e.getCapitalSocial()) : ""))
             .append("</dl><p class=\"sub\">Fonte: BrasilAPI. Mostra a situação de hoje, não a da data do contrato.</p>");
        }
        h.append("</div>");
    }

    private static String abertura(Empresa e) {
        long meses = e.mesesDeAtividade(LocalDate.now());
        if (meses < 0) {
            return e.getInicioAtividade();
        }
        return Rotulos.data(e.getInicioAtividade()) + "  ("
                + Rotulos.plural((int) (meses / 12), "ano", "anos") + " e "
                + Rotulos.plural((int) (meses % 12), "mês", "meses") + ")";
    }
}
