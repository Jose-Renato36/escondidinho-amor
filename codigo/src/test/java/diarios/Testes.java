package diarios;

import diarios.analise.GrafoNormas;
import diarios.analise.LeituraDoAto;
import diarios.analise.PainelContratos;
import diarios.coleta.EstadoFonte;
import diarios.coleta.Fonte;
import diarios.coleta.Fontes;
import diarios.coleta.Json;
import diarios.coleta.Municipio;
import diarios.coleta.ResultadoColeta;
import diarios.coleta.Rodada;
import diarios.erros.DiarioIlegivelException;
import diarios.etapas.Extracao;
import diarios.etapas.Fragmentacao;
import diarios.etapas.Ingestao;
import diarios.etapas.Limpeza;
import diarios.etapas.Portao;
import diarios.etapas.Privacidade;
import diarios.modelo.Decisao;
import diarios.servidor.Formulario;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import diarios.extratores.ExtratorCnpj;
import diarios.extratores.ExtratorReferencia;
import diarios.extratores.ExtratorValor;
import diarios.modelo.Ato;
import diarios.modelo.Diario;
import diarios.modelo.Fato;
import diarios.persistencia.Banco;
import diarios.persistencia.ExportadorCsv;
import java.sql.SQLException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Testes {

    @BeforeAll
    static void usarPortuguesDoBrasil() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"));
    }

    @Test
    @DisplayName("formata real em Windows portugues")
    void formataReal() {
        conferir("formata real em Windows portugues", "R$ 8.323.312,07",
                diarios.modelo.Contrato.formatarReal(new java.math.BigDecimal("8323312.07")));
    }

    @Test
    @DisplayName("ExtratorValor")
    void testarExtratorValor() {
        ExtratorValor e = new ExtratorValor();

        List<Fato> achados = e.extrair("valor global de R$ 184.500,00 para o exercicio");
        conferir("acha um valor", 1, achados.size());
        conferir("valor certo", "R$ 184.500,00", achados.get(0).getValor());
        conferir("converte para numero", new java.math.BigDecimal("184500.00"), ExtratorValor.paraNumero("R$ 184.500,00"));
        conferir("ignora R$ sem centavos", 0, e.extrair("multa de R$ 18 por dia").size());

        String texto = "abcde R$ 1.000,00 fim";
        Fato f = e.extrair(texto).get(0);
        conferir("span aponta certo", "R$ 1.000,00",
                texto.substring(f.getInicio(), f.getFim()));
    }

    @Test
    @DisplayName("ExtratorCnpj")
    void testarExtratorCnpj() {
        ExtratorCnpj e = new ExtratorCnpj();

        String real = "Deferidos: AKASULO, CNPJ: 48.356.311/0001-14; FLB ATACADO LTDA";
        List<Fato> achados = e.extrair(real);
        conferir("acha o CNPJ", 1, achados.size());
        conferir("CNPJ certo", "48.356.311/0001-14", achados.get(0).getValor());
        conferir("nao confunde com CPF", 0, e.extrair("CPF 069.555.516-20").size());
    }

    @Test
    @DisplayName("ExtratorReferencia")
    void testarExtratorReferencia() {
        ExtratorReferencia e = new ExtratorReferencia();

        conferir("lei simples", "lei:11065",
                e.extrair("da Lei nº 11.065, de 2017").get(0).getValor());

        List<Fato> comSigla =
                e.extrair("O Art. 2º da Portaria SMC nº 073/2025 passa a vigorar");
        conferir("portaria com sigla de orgao", 1, comSigla.size());
        conferir("numero da portaria", "portaria:073", comSigla.get(0).getValor());

        conferir("grafias diferentes, mesma norma",
                e.extrair("Lei nº 11.065").get(0).getValor(),
                e.extrair("LEI MUNICIPAL 11065").get(0).getValor());
    }

    @Test
    @DisplayName("Ingestao")
    void testarIngestao() {
        conferir("le o municipio do nome", "belo-horizonte",
                Ingestao.municipioDe("belo-horizonte_2026-03-25.txt"));
        conferir("le a data do nome", "2026-03-25",
                Ingestao.dataDe("belo-horizonte_2026-03-25.txt"));
    }

    @Test
    @DisplayName("Fonte")
    void testarFonte() {
        Fonte f = new Fonte();
        conferir("27 capitais", 27, f.todos().size());
        conferir("acha por nome", "3106200", f.porNome("belo").getCodigo());
        conferir("acha por codigo", "Recife", f.porNome("2611606").getNome());
        conferir("nome de arquivo sem acento", "belo-horizonte",
                f.porNome("3106200").getApelido());
        conferir("sao paulo vira sao-paulo", "sao-paulo", f.porNome("3550308").getApelido());
        conferir("conjunto padrao tem 5", 5, f.padrao().size());
        conferir("municipio inexistente devolve nulo", true, f.porNome("xyz123") == null);
    }

    @Test
    @DisplayName("Json")
    void testarJson() {
        String resposta = "{\"total_gazettes\":2,\"gazettes\":["
                + "{\"date\":\"2026-03-25\",\"txt_url\":\"http://a/1.txt\",\"edition\":\"7466\"},"
                + "{\"date\":\"2026-03-26\",\"txt_url\":null}]}";

        List<String> objetos = Json.objetos(resposta, "gazettes");
        conferir("separa as duas edicoes", 2, objetos.size());
        conferir("le a data", "2026-03-25", Json.campo(objetos.get(0), "date"));
        conferir("le a url", "http://a/1.txt", Json.campo(objetos.get(0), "txt_url"));
        conferir("url nula vira vazio", "", Json.campo(objetos.get(1), "txt_url"));
        conferir("chave ausente vira vazio", "", Json.campo(objetos.get(1), "edition"));

        String comAcento = "{\"gazettes\":[{\"territory_name\":\"Macei\\u00f3\"}]}";
        conferir("decodifica acento escapado", "Maceió",
                Json.campo(Json.objetos(comAcento, "gazettes").get(0), "territory_name"));

        String semAspas = "{\"territory_id\": 3106200, \"is_extra_edition\": false, \"x\": null}";
        conferir("le numero sem aspas", "3106200", Json.campo(semAspas, "territory_id"));
        conferir("le booleano", "false", Json.campo(semAspas, "is_extra_edition"));
        conferir("null sem aspas vira vazio", "", Json.campo(semAspas, "x"));
    }

    @Test
    @DisplayName("Fontes: ligar, desligar e lembrar")
    void testarFontes() {
        Path pasta;
        try {
            pasta = Files.createTempDirectory("fontes-teste");
        } catch (IOException e) {
            marcar(false, "criar pasta temporaria", e.getMessage());
            return;
        }

        Fontes primeira = new Fontes(pasta.toString());
        conferir("comeca com as 27 capitais", 27, primeira.todas().size());
        conferir("sem arquivo, liga as 5 do padrao", 5, primeira.ligadas().size());

        primeira.alternar("3550308");
        conferir("ligar Sao Paulo soma uma", 6, primeira.ligadas().size());
        primeira.alternar("3106200");
        conferir("desligar BH tira uma", 5, primeira.ligadas().size());

        List<Municipio> achados = new ArrayList<>();
        achados.add(new Municipio("3509502", "Campinas", "SP"));
        achados.add(new Municipio("3550308", "Sao Paulo", "SP"));
        conferir("descoberta so conta o que e novo", 1,
                primeira.adicionarDescobertas(achados, "agora"));
        conferir("descoberta entra desligada", false, primeira.doCodigo("3509502").isLigada());
        conferir("descoberta vira COM_DADO", EstadoFonte.COM_DADO,
                primeira.doCodigo("3509502").getStatus());

        Fontes reaberta = new Fontes(pasta.toString());
        conferir("ao reabrir lembra quantas estao ligadas", 5, reaberta.ligadas().size());
        conferir("ao reabrir lembra que SP esta ligada", true, reaberta.doCodigo("3550308").isLigada());
        conferir("ao reabrir lembra que BH esta desligada", false,
                reaberta.doCodigo("3106200").isLigada());
        conferir("ao reabrir lembra a descoberta", 28, reaberta.todas().size());

        reaberta.ligarTodas(false);
        conferir("desligar todas zera", 0, new Fontes(pasta.toString()).ligadas().size());

        ResultadoColeta falha = new ResultadoColeta();
        falha.marcarFalhaDeRede("sem rede");
        EstadoFonte e = new EstadoFonte(new Municipio("1", "X", "XX"), true, false);
        e.registrarResultado("agora", falha, "2026-03-20", "2026-03-25");
        conferir("falha de rede vira FALHOU", EstadoFonte.FALHOU, e.getStatus());

        ResultadoColeta vazio = new ResultadoColeta();
        e.registrarResultado("agora", vazio, "2026-03-20", "2026-03-25");
        conferir("sem edicao vira SEM_EDICAO", EstadoFonte.SEM_EDICAO, e.getStatus());

        conferir("sem edicao no periodo: pula o mesmo periodo", true,
                e.jaCobre("2026-03-20", "2026-03-25"));
        conferir("sem edicao: pula periodo menor, dentro do coberto", true,
                e.jaCobre("2026-03-24", "2026-03-25"));
        conferir("periodo maior que o coberto: coleta", false,
                e.jaCobre("2026-03-10", "2026-03-25"));
        conferir("dia seguinte (periodo novo): coleta", false,
                e.jaCobre("2026-03-21", "2026-03-26"));

        ResultadoColeta baixou = new ResultadoColeta();
        baixou.contarBaixado();
        e.registrarResultado("agora", baixou, "2026-03-20", "2026-03-25");
        conferir("com dado: pula", true, e.jaCobre("2026-03-20", "2026-03-25"));

        ResultadoColeta soPdf = new ResultadoColeta();
        soPdf.contarSemTexto();
        e.registrarResultado("agora", soPdf, "2026-03-20", "2026-03-25");
        conferir("so PDF conta como sem conteudo: pula", true, e.jaCobre("2026-03-20", "2026-03-25"));

        e.registrarResultado("agora", falha, "2026-03-20", "2026-03-25");
        conferir("falhou: nao pula, coleta de novo", false, e.jaCobre("2026-03-20", "2026-03-25"));

        EstadoFonte nunca = new EstadoFonte(new Municipio("2", "Y", "YY"), true, false);
        conferir("nunca tentada: nao pula", false, nunca.jaCobre("2026-03-20", "2026-03-25"));

        Path pasta2;
        try {
            pasta2 = Files.createTempDirectory("fontes-cobertura");
        } catch (IOException ex) {
            marcar(false, "criar pasta temporaria", ex.getMessage());
            return;
        }
        Fontes antes = new Fontes(pasta2.toString());
        antes.doCodigo("3106200").registrarResultado("agora", baixou, "2026-03-20", "2026-03-25");
        antes.salvar();
        Fontes depois = new Fontes(pasta2.toString());
        conferir("a cobertura sobrevive a fechar e abrir o programa", true,
                depois.doCodigo("3106200").jaCobre("2026-03-20", "2026-03-25"));
        conferir("fonte nao coletada continua sem cobertura", false,
                depois.doCodigo("2611606").jaCobre("2026-03-20", "2026-03-25"));    }

    @Test
    @DisplayName("Formulario")
    void testarFormulario() {
        conferir("le parametro", "7", Formulario.parametro("dias=7&x=1", "dias"));
        conferir("decodifica espaco e acento", "sao joao",
                Formulario.parametro("q=sao+jo%C3%A3o", "q").replace("ã", "a"));
        conferir("inteiro invalido cai no padrao", 1, Formulario.inteiro("dias=abc", "dias", 1));
        conferir("parametro ausente vira vazio", "", Formulario.parametro("a=1", "b"));
        conferir("codifica e decodifica o nome do arquivo", "belo-horizonte_2026-03-25.txt",
                Formulario.parametro("arquivo=" + Formulario.codificar(
                        "belo-horizonte_2026-03-25.txt"), "arquivo"));
    }

    @Test
    @DisplayName("Privacidade")
    void testarPrivacidade() {
        String original = "servidor, CPF 069.555.516-20, lotado";
        String mascarado = Privacidade.mascararCpf(original);
        conferir("mascara o CPF", "servidor, CPF ***.***.***-20, lotado", mascarado);
        conferir("mantem o tamanho (os spans continuam valendo)", original.length(),
                mascarado.length());
        conferir("nao mexe em CNPJ", "48.356.311/0001-14",
                Privacidade.mascararCpf("48.356.311/0001-14"));
    }

    @Test
    @DisplayName("Rodada: historico gravado e relido")
    void testarRodada() {
        Rodada r = new Rodada("2026-03-25 10:00:00", "coleta", 3, "2026-03-22", "2026-03-25");
        ResultadoColeta rc = new ResultadoColeta();
        rc.contarBaixado();
        rc.contarBaixado();
        rc.contarJaExistia();
        r.adicionar(rc);
        r.finalizar("2026-03-25 10:01:00", "ok; tudo certo");

        Rodada relida = Rodada.daLinha(r.paraLinha());
        conferir("relida nao e nula", true, relida != null);
        conferir("mantem os baixados", 2, relida.baixados());
        conferir("mantem os que ja existiam", 1, relida.jaExistiam());
        conferir("ponto e virgula da observacao nao quebra a linha", "ok, tudo certo",
                relida.getObservacao());
    }

    @Test
    @DisplayName("PainelContratos: papel de cada CNPJ")
    void testarPapeis() {

        String trechoReal = "NOTIFICADO: ACACIA COMERCIO DE MEDICAMENTOS LTDA., CNPJ N "
                + "03.945.035/0001-91\nNOTIFICANTE: HOSPITAL METROPOLITANO ODILON BEHRENS, "
                + "sito na Rua Formiga, n. 50, Bairro Sao Cristovao, Belo Horizonte/MG, "
                + "inscrito no CNPJ sob o n\n16.692.121/0001-81, neste ato representado. "
                + "Multa de R$ 2.461,28 devida.";

        Diario d = new Diario("teste_2026-03-25.txt", "teste", "2026-03-25", trechoReal);
        d.registrarLimpeza(trechoReal, 0);
        d.adicionarAto(new Ato("teste", "2026-03-25", "TERMO", "1",
                "TERMO", trechoReal, 0));
        new Extracao().extrair(d);

        List<Diario> lista = new ArrayList<>();
        lista.add(d);

        PainelContratos p = new PainelContratos();
        p.processar(lista);

        conferir("o orgao que multa nao vira fornecedor", 1,
                p.contarDescartadosDoPapel(PainelContratos.LADO_MUNICIPIO));
        conferir("a empresa multada nao vira fornecedor", 1,
                p.contarDescartadosDoPapel(PainelContratos.NOTIFICADO));
        conferir("nenhum contrato neste trecho", 0, p.getContratos().size());
        conferir("multa nao entra no total", 0, p.total().signum());
    }

    private String contratadaLida(String credor, String cnpj) {
        String texto = "EXTRATO DO TERMO. Atracao Artistica ORQUESTRA EXEMPLO; " + credor
                + ", inscrito no CNPJ nº " + cnpj + "; uma apresentacao no valor global de R$ 3.000,00.";
        Diario d = new Diario("teste_2026-03-25.txt", "teste", "2026-03-25", texto);
        d.registrarLimpeza(texto, 0);
        d.adicionarAto(new Ato("teste", "2026-03-25", "EXTRATO", "1", "EXTRATO", texto, 0));
        new Extracao().extrair(d);
        PainelContratos p = new PainelContratos();
        p.processar(List.of(d));
        return p.getContratos().get(0).getContratada();
    }

    @Test
    @DisplayName("PainelContratos: nome de MEI, que comeca com os numeros do proprio CNPJ")
    void testarNomeDeMei() {
        String cnpj = "11.222.333/0001-81";
        conferir("nome quebrado em duas linhas", "FULANA DE TAL DA SILVA",
                contratadaLida("Credor: 11.222.333 FULANA DE TAL DA\nSILVA", cnpj));
        conferir("sem espaco depois dos dois-pontos", "FULANA DE TAL",
                contratadaLida("CREDOR:11.222.333 FULANA DE TAL", cnpj));
        conferir("numeros sem pontos", "BELTRANO D'AVILA",
                contratadaLida("Credor: 11222333 BELTRANO D'AVILA", cnpj));
        conferir("numeros de outro CNPJ nao contam", "(nao identificada)",
                contratadaLida("Credor: 99.888.777 FULANA DE TAL", cnpj));
    }

    @Test
    @DisplayName("pipeline completo, sobre os diarios reais")
    void testarPipelineCompleto() {

        List<String> falhas = new ArrayList<>();
        List<Diario> lidos = new Ingestao(Aplicacao.PASTA_DIARIOS).lerTodos(falhas, new HashMap<>());
        conferirMaiorQue("leu diarios da pasta", lidos.size(), 1);

        Limpeza limpeza = new Limpeza();
        Extracao extracao = new Extracao();
        Portao portao = new Portao();

        int recusados = 0;
        List<Diario> ok = new ArrayList<>();

        for (Diario d : lidos) {
            try {
                limpeza.limpar(d);
            } catch (DiarioIlegivelException ex) {
                recusados++;
                continue;
            }
            new Fragmentacao().fragmentar(d);
            extracao.extrair(d);
            portao.avaliar(d);
            ok.add(d);
        }

        conferir("recusa o diario escaneado", 1, recusados);
        conferirMaiorQue("processa diario bom", ok.size(), 0);

        Diario bh = ok.get(0);
        conferirMaiorQue("encontrou atos", bh.getAtos().size(), 50);
        conferirMaiorQue("descartou titulos sem corpo", bh.getTitulosDescartados(), 50);
        conferirMaiorQue("extraiu fatos", contarFatos(bh), 500);
        conferirMaiorQue("aceitou atos", bh.contar(Decisao.ACEITO), 30);

        boolean todosDecididos = true;
        for (Ato a : bh.getAtos()) {
            if (a.getMotivo().isEmpty() || a.getDecisao() == null) {
                todosDecididos = false;
            }
        }
        conferir("todo ato tem decisao e motivo", true, todosDecididos);

        List<String> identidades = new ArrayList<>();
        boolean repetida = false;
        for (Ato a : bh.getAtos()) {
            if (identidades.contains(a.getIdentidade())) {
                repetida = true;
            }
            identidades.add(a.getIdentidade());
        }
        conferir("nenhuma identidade repetida no mesmo diario", false, repetida);

        boolean spansValidos = true;
        String texto = bh.getTextoLimpo();
        for (Ato a : bh.getAtos()) {
            for (Fato f : a.getFatos()) {
                if (f.getInicio() < 0 || f.getFim() > texto.length()
                        || f.getInicio() >= f.getFim()) {
                    spansValidos = false;
                }
            }
        }
        conferir("todo span cabe no texto", true, spansValidos);

        GrafoNormas grafo = new GrafoNormas();
        grafo.processar(ok);
        conferirMaiorQue("montou o grafo", grafo.getArestas().size(), 50);

        PainelContratos painel = new PainelContratos();
        painel.processar(ok);
        LeituraDoAto leitor = new LeituraDoAto(painel, grafo);
        int comLeitura = 0;
        int contratosLidos = 0;
        for (Ato a : bh.getAtos()) {
            String leitura = leitor.ler(a, bh.getData());
            if (!leitura.isEmpty()) {
                comLeitura++;
            }
            if (leitura.startsWith("Contrata ")) {
                contratosLidos++;
            }
        }
        conferir("todo ato ganha uma leitura", bh.getAtos().size(), comLeitura);
        conferirMaiorQue("leitura reconhece contratacoes", contratosLidos, 5);
        conferir("mesma entrada, mesma leitura (deterministico)",
                leitor.ler(bh.getAtos().get(0), bh.getData()),
                new LeituraDoAto(painel, grafo).ler(bh.getAtos().get(0), bh.getData()));

        testarBancoComDadosReais(ok, painel, grafo);
    }

    private static Path bancoDeTeste;

    private static String arquivoTemporario() throws IOException {
        bancoDeTeste = Files.createTempFile("diarios-teste", ".db");
        bancoDeTeste.toFile().deleteOnExit();
        return bancoDeTeste.toString();
    }

    private static int contarLinhas(String tabela) throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + bancoDeTeste);
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabela)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void testarBancoComDadosReais(List<Diario> ok, PainelContratos painel,
                                                 GrafoNormas grafo) {
        try (Banco banco = Banco.emArquivo(arquivoTemporario())) {
            banco.salvar(ok, painel, grafo);

            int totalAtos = 0;
            for (Diario d : ok) {
                totalAtos += d.getAtos().size();
            }
            conferir("o banco tem todos os atos", totalAtos, contarLinhas("atos"));
            conferir("o banco tem todos os contratos", painel.getContratos().size(),
                    contarLinhas("contratos"));
            conferir("o banco tem todas as relacoes", grafo.getArestas().size(),
                    contarLinhas("relacoes"));

            double somaSql = 0;
            List<String> municipios = new ArrayList<>();
            for (Diario d : ok) {
                municipios.add(d.getMunicipio());
            }
            for (Object[] linha : banco.valorPorMunicipio(municipios, "0000-00-00", "9999-99-99")) {
                somaSql += ((Number) linha[1]).doubleValue();
            }
            marcar(Math.abs(somaSql - painel.total().doubleValue()) < 0.01,
                    "SQL soma o mesmo total que o PainelContratos",
                    "sql " + somaSql + " x painel " + painel.total());

            List<diarios.analise.Fornecedor> rankingJava = painel.ranking();
            List<Object[]> rankingSql = banco.maioresFornecedores(1, municipios, "0000-00-00", "9999-99-99");
            conferir("o maior fornecedor no SQL e o mesmo do ranking em Java",
                    rankingJava.get(0).getCnpj(), rankingSql.get(0)[0]);

            banco.salvar(ok, painel, grafo);
            conferir("salvar de novo troca o conteudo, nao duplica", totalAtos,
                    contarLinhas("atos"));
        } catch (SQLException | IOException e) {
            marcar(false, "banco SQLite", e.getMessage());
        }
    }

    @Test
    @DisplayName("ExportadorCsv")
    void testarCsv() {
        try {
            Path arquivo = Files.createTempFile("diarios-teste", ".csv");
            List<String[]> linhas = new ArrayList<>();
            linhas.add(new String[] {"Padaria \"Boa\"; Ltda", "R$ 1.000,00", null});
            ExportadorCsv.escrever(arquivo, new String[] {"nome", "valor", "obs"}, linhas);
            String texto = Files.readString(arquivo, java.nio.charset.StandardCharsets.UTF_8);
            Files.deleteIfExists(arquivo);
            conferir("comeca com BOM para o Excel abrir os acentos", true, texto.startsWith("\uFEFF"));
            conferir("cabecalho separado por ponto e virgula", true,
                    texto.contains("nome;valor;obs\r\n"));
            conferir("campo com aspas e ponto e virgula e protegido", true,
                    texto.contains("\"Padaria \"\"Boa\"\"; Ltda\";R$ 1.000,00;\r\n"));
        } catch (IOException e) {
            marcar(false, "ExportadorCsv", e.getMessage());
        }
    }

    private static int contarFatos(Diario d) {
        int n = 0;
        for (Ato a : d.getAtos()) {
            n += a.getFatos().size();
        }
        return n;
    }

    private static void conferir(String nome, Object esperado, Object obtido) {
        assertEquals(esperado, obtido, nome);
    }

    private static void conferirMaiorQue(String nome, int obtido, int minimo) {
        assertTrue(obtido > minimo, nome + ": esperado > " + minimo + ", obtido " + obtido);
    }

    private static void marcar(boolean ok, String nome, String detalhe) {
        assertTrue(ok, nome + " - " + detalhe);
    }
}
