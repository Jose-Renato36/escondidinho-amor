package diarios.etapas;

import diarios.modelo.Diario;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Ingestao {

    private final String pasta;

    public Ingestao(String pasta) {
        this.pasta = pasta;
    }

    public List<Diario> lerTodos(List<String> falhas) {
        return lerTodos(falhas, new HashMap<>());
    }

    /**
     * Le os diarios da pasta. Arquivo que nao mudou (mesmo nome, tamanho e data) volta do
     * mapa ja processado, sem ser lido de novo; o mapa sai atualizado.
     */
    public List<Diario> lerTodos(List<String> falhas, Map<String, Diario> jaLidos) {
        Map<String, Diario> atuais = new HashMap<>();
        List<Diario> lidos = new ArrayList<>();
        List<Path> arquivos = new ArrayList<>();

        try (DirectoryStream<Path> fluxo = Files.newDirectoryStream(Paths.get(pasta), "*.txt")) {
            for (Path p : fluxo) {
                arquivos.add(p);
            }
        } catch (IOException e) {
            falhas.add("nao foi possivel abrir a pasta '" + pasta + "': " + e.getMessage());
            return lidos;
        }

        Collections.sort(arquivos);

        for (Path p : arquivos) {
            String nome = p.getFileName().toString();
            try {
                String chave = nome + "|" + Files.size(p) + "|" + Files.getLastModifiedTime(p).toMillis();
                Diario d = jaLidos.get(chave);
                if (d == null) {
                    d = new Diario(nome, municipioDe(nome), dataDe(nome),
                            Files.readString(p, StandardCharsets.UTF_8));
                    d.lembrarOrigem(p.toAbsolutePath());
                }
                atuais.put(chave, d);
                lidos.add(d);
            } catch (IOException e) {
                falhas.add(nome + ": falha de leitura - " + e.getMessage());
            }
        }
        jaLidos.clear();
        jaLidos.putAll(atuais);
        return lidos;
    }

    public static String municipioDe(String nomeArquivo) {
        int sep = nomeArquivo.indexOf('_');
        return sep > 0 ? nomeArquivo.substring(0, sep) : "desconhecido";
    }

    public static String dataDe(String nomeArquivo) {
        int sep = nomeArquivo.indexOf('_');
        if (sep < 0 || nomeArquivo.length() < sep + 11) {
            return "0000-00-00";
        }
        return nomeArquivo.substring(sep + 1, sep + 11);
    }
}
