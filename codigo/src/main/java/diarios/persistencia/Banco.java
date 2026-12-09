package diarios.persistencia;

import diarios.analise.GrafoNormas;
import diarios.analise.PainelContratos;
import diarios.modelo.Ato;
import diarios.modelo.Contrato;
import diarios.modelo.Diario;
import diarios.modelo.Relacao;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Banco implements AutoCloseable {

    public static final String ARQUIVO_PADRAO = "dados/saida/diarios.db";

    private final Connection conexao;

    public Banco(String url) throws SQLException {
        this.conexao = DriverManager.getConnection(url);
        try (Statement st = conexao.createStatement()) {
            st.execute("PRAGMA synchronous = NORMAL");
            st.execute("PRAGMA journal_mode = WAL");
        }
        criarTabelas();
    }

    public static Banco emArquivo(String caminho) throws SQLException {
        return new Banco("jdbc:sqlite:" + caminho);
    }

    public static Banco emMemoria() throws SQLException {
        return new Banco("jdbc:sqlite::memory:");
    }

    private void criarTabelas() throws SQLException {
        try (Statement st = conexao.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS atos ("
                    + "identidade TEXT PRIMARY KEY, municipio TEXT, data TEXT, especie TEXT, "
                    + "numero TEXT, titulo TEXT, decisao TEXT, motivo TEXT, arquivo TEXT, texto TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS contratos ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, municipio TEXT, data TEXT, cnpj TEXT, "
                    + "contratada TEXT, papel TEXT, valor REAL, processo TEXT, ato TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS empresas ("
                    + "cnpj TEXT PRIMARY KEY, json TEXT, consultado_em TEXT)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS contratos_por_data ON contratos (data, municipio)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS relacoes ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, origem TEXT, acao TEXT, alvo TEXT)");
        }
    }

    public synchronized void salvar(List<Diario> diarios, PainelContratos painel, GrafoNormas grafo)
            throws SQLException {
        conexao.setAutoCommit(false);
        try {
            try (Statement st = conexao.createStatement()) {
                st.executeUpdate("DELETE FROM atos");
                st.executeUpdate("DELETE FROM contratos");
                st.executeUpdate("DELETE FROM relacoes");
            }
            gravarAtos(diarios);
            gravarContratos(painel.getContratos());
            gravarRelacoes(grafo.getArestas());
            conexao.commit();
        } catch (SQLException | RuntimeException e) {
            conexao.rollback();
            throw e;
        } finally {
            conexao.setAutoCommit(true);
        }
    }

    private void gravarAtos(List<Diario> diarios) throws SQLException {
        String sql = "INSERT OR REPLACE INTO atos VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conexao.prepareStatement(sql)) {
            for (Diario d : diarios) {
                for (Ato a : d.getAtos()) {
                    ps.setString(1, a.getIdentidade());
                    ps.setString(2, a.getMunicipio());
                    ps.setString(3, a.getDataDiario());
                    ps.setString(4, a.getEspecie());
                    ps.setString(5, a.getNumero());
                    ps.setString(6, a.getTitulo());
                    ps.setString(7, a.getDecisao().name());
                    ps.setString(8, a.getMotivo());
                    ps.setString(9, d.getArquivo());
                    ps.setString(10, a.getTexto());
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void gravarContratos(List<Contrato> contratos) throws SQLException {
        String sql = "INSERT INTO contratos (municipio, data, cnpj, contratada, papel, valor, "
                + "processo, ato) VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conexao.prepareStatement(sql)) {
            for (Contrato c : contratos) {
                ps.setString(1, c.getMunicipio());
                ps.setString(2, c.getData());
                ps.setString(3, c.getCnpj());
                ps.setString(4, c.getContratada());
                ps.setString(5, c.getPapel());
                ps.setDouble(6, c.getValor().doubleValue());
                ps.setString(7, c.getProcesso());
                ps.setString(8, c.getIdentidadeAto());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void gravarRelacoes(List<Relacao> relacoes) throws SQLException {
        String sql = "INSERT INTO relacoes (origem, acao, alvo) VALUES (?,?,?)";
        try (PreparedStatement ps = conexao.prepareStatement(sql)) {
            for (Relacao r : relacoes) {
                ps.setString(1, r.getOrigem());
                ps.setString(2, r.getAcao().name());
                ps.setString(3, r.getAlvo());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public synchronized Optional<String> jsonDaEmpresa(String cnpj) throws SQLException {
        try (PreparedStatement ps = conexao.prepareStatement("SELECT json FROM empresas WHERE cnpj = ?")) {
            ps.setString(1, cnpj);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        }
    }

    public synchronized void guardarEmpresa(String cnpj, String json, String quando) throws SQLException {
        try (PreparedStatement ps = conexao.prepareStatement(
                "INSERT OR REPLACE INTO empresas (cnpj, json, consultado_em) VALUES (?,?,?)")) {
            ps.setString(1, cnpj);
            ps.setString(2, json);
            ps.setString(3, quando);
            ps.executeUpdate();
        }
    }

    public synchronized List<Object[]> valorPorMunicipio(List<String> municipios, String de, String ate)
            throws SQLException {
        return filtrada("SELECT municipio, SUM(valor), COUNT(*) FROM contratos",
                "GROUP BY municipio ORDER BY SUM(valor) DESC", 3, municipios, de, ate);
    }

    public synchronized List<Object[]> maioresFornecedores(int limite, List<String> municipios,
                                                                String de, String ate) throws SQLException {
        return filtrada("SELECT cnpj, MAX(contratada), SUM(valor), COUNT(*) FROM contratos",
                "GROUP BY cnpj ORDER BY SUM(valor) DESC LIMIT " + Math.max(1, limite), 4, municipios, de, ate);
    }

    public synchronized List<Object[]> atosPorDecisao(List<String> municipios, String de, String ate)
            throws SQLException {
        return filtrada("SELECT decisao, COUNT(*) FROM atos",
                "GROUP BY decisao ORDER BY COUNT(*) DESC", 2, municipios, de, ate);
    }

    private List<Object[]> filtrada(String selecao, String agrupamento, int colunas,
                                         List<String> municipios, String de, String ate) throws SQLException {
        List<Object[]> linhas = new ArrayList<>();
        if (municipios.isEmpty()) {
            return linhas;
        }
        String interrogacoes = "?" + ",?".repeat(municipios.size() - 1);
        String sql = selecao + " WHERE data BETWEEN ? AND ? AND municipio IN (" + interrogacoes + ") "
                + agrupamento;
        try (PreparedStatement ps = conexao.prepareStatement(sql)) {
            ps.setString(1, de);
            ps.setString(2, ate);
            for (int i = 0; i < municipios.size(); i++) {
                ps.setString(i + 3, municipios.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    linhas.add(lerLinha(rs, colunas));
                }
            }
        }
        return linhas;
    }

    private static Object[] lerLinha(ResultSet rs, int colunas) throws SQLException {
        Object[] linha = new Object[colunas];
        for (int i = 0; i < colunas; i++) {
            linha[i] = rs.getObject(i + 1);
        }
        return linha;
    }

    @Override
    public synchronized void close() throws SQLException {
        conexao.close();
    }
}
