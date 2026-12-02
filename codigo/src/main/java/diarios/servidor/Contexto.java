package diarios.servidor;

import diarios.Aplicacao;
import diarios.analise.Rotulos;
import diarios.empresas.Cnpj;
import diarios.empresas.ClienteBrasilApi;
import diarios.empresas.Empresa;
import diarios.empresas.ServicoEmpresas;
import diarios.modelo.Ato;
import diarios.modelo.Diario;
import diarios.persistencia.Banco;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Optional;

/**
 * O que as paginas compartilham entre um pedido e outro: o banco, os atos por identidade, as
 * fichas ja lidas e a consulta em lote na Receita.
 */
class Contexto {

    final Aplicacao app;
    final Banco banco;
    private final ServicoEmpresas empresas;

    private ArrayList<Diario> indexados = null;
    private final HashMap<String, Ato> atos = new HashMap<>();
    private final HashMap<Ato, Diario> donos = new HashMap<>();
    private final HashMap<String, Optional<Empresa>> fichas = new HashMap<>();

    private volatile String consultando = ""; // andamento da consulta em lote; vazio = parada

    Contexto(Aplicacao app) {
        this(app, abrirBanco(), new ClienteBrasilApi());
    }

    Contexto(Aplicacao app, Banco banco, ClienteBrasilApi cliente) {
        this.app = app;
        this.banco = banco;
        this.empresas = new ServicoEmpresas(banco, cliente);
    }

    private static Banco abrirBanco() {
        try {
            return Banco.emArquivo(Banco.ARQUIVO_PADRAO);
        } catch (SQLException e) {
            System.out.println("aviso: sem banco em arquivo (" + e.getMessage() + "); usando memoria");
            try {
                return Banco.emMemoria();
            } catch (SQLException ex) {
                throw new IllegalStateException("SQLite indisponivel", ex);
            }
        }
    }

    /** Se a pasta foi relida desde o ultimo pedido, refaz os indices e a copia no banco. */
    synchronized void sincronizar() throws SQLException {
        ArrayList<Diario> atuais = app.getDiarios();
        if (atuais == indexados) {
            return;
        }
        Rotulos.conhecer(app.getFontes().todas());
        atos.clear();
        donos.clear();
        for (Diario d : atuais) {
            for (Ato a : d.getAtos()) {
                atos.put(a.getIdentidade(), a);
                donos.put(a, d);
            }
        }
        banco.salvar(atuais, app.getPainel(), app.getGrafo());
        indexados = atuais;
    }

    synchronized Ato ato(String identidade) {
        return atos.get(identidade);
    }

    synchronized Diario diarioDe(Ato ato) {
        return donos.get(ato);
    }

    /** A ficha ja guardada no banco, ou null. Nunca usa a rede. */
    synchronized Empresa ficha(String cnpj) {
        Optional<Empresa> guardada = fichas.get(cnpj);
        if (guardada == null) {
            try {
                guardada = empresas.doCache(cnpj);
            } catch (SQLException e) {
                return null;
            }
            fichas.put(cnpj, guardada);
        }
        return guardada.orElse(null);
    }

    /** A razao social da Receita quando ja foi consultada; senao o nome lido no diario. */
    String nomeDaEmpresa(String cnpj, String nomeLido) {
        Empresa e = ficha(cnpj);
        if (e != null && !e.getRazaoSocial().isEmpty()) {
            return e.getRazaoSocial();
        }
        return Rotulos.empresa(nomeLido);
    }

    /** Consulta uma empresa agora. Devolve "" se deu certo, ou a mensagem do erro. */
    String consultar(String cnpj) {
        try {
            empresas.buscar(cnpj);
            esquecerFichas();
            return "";
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    /** Consulta varias em segundo plano (o cliente ja espera 1 s entre chamadas). */
    synchronized boolean consultarVarias(ArrayList<String> cnpjs) {
        if (!consultando.isEmpty()) {
            return false;
        }
        consultando = "consultando 1 de " + cnpjs.size();
        Thread t = new Thread(() -> {
            try {
                for (int i = 0; i < cnpjs.size(); i++) {
                    consultando = "consultando " + (i + 1) + " de " + cnpjs.size();
                    if (Cnpj.valido(cnpjs.get(i))) {
                        consultar(cnpjs.get(i));
                    }
                }
            } finally {
                consultando = "";
            }
        }, "consulta-todas");
        t.setDaemon(true);
        t.start();
        return true;
    }

    String getConsultando() {
        return consultando;
    }

    private synchronized void esquecerFichas() {
        fichas.clear();
    }
}
