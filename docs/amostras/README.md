# Amostras reais das APIs

**Objetivo:** salvar aqui uma resposta real de cada fonte, para a próxima sessão escrever os clientes
com os nomes de campo **certos** (hoje alguns são suposição; veja a seção 9 do `../PLANO.md`).

São dados **públicos**. Mesmo assim, não commite arquivos grandes: peça poucos itens (`size=2`).

No Windows (cmd ou PowerShell) use `curl.exe` (com `.exe`). Rode dentro da pasta `docs/amostras/`.

## 1. BrasilAPI (CNPJ) ✅ endereço confirmado
```
curl.exe -s "https://brasilapi.com.br/api/cnpj/v1/00000000000191" -o brasilapi-cnpj.json
```
(`00000000000191` é o CNPJ do Banco do Brasil, só para ter um exemplo válido.)
Depois, um CNPJ de fornecedor real do projeto, por exemplo `39316457000145`:
```
curl.exe -s "https://brasilapi.com.br/api/cnpj/v1/39316457000145" -o brasilapi-cnpj-fornecedor.json
```
**O que conferir:** estão presentes `razao_social`, `descricao_situacao_cadastral`,
`data_inicio_atividade`, `cnae_fiscal_descricao`, `descricao_porte` (ou `porte`), `capital_social`,
`municipio`, `uf` e a lista `qsa`? Anote qualquer diferença.

## 2. Querido Diário ✅ mesmo formato que o programa já usa
```
curl.exe -s "https://api.queridodiario.org.br/gazettes?territory_ids=3106200&published_since=2026-03-20&published_until=2026-03-25&size=2" -o querido-diario.json
```
(3106200 = Belo Horizonte.)

## 3. PNCP ⚠️ parâmetros a confirmar no Swagger
1. Abra <https://pncp.gov.br/api/consulta/swagger-ui/index.html>.
2. Procure **"Consultar Contratos por Data de Publicação"** (grupo de contratos), clique em *Try it out*,
   preencha as datas de uma semana e peça poucos itens por página, e *Execute*.
3. Copie o **Request URL** que o Swagger mostra e rode com `curl.exe`:
   ```
   curl.exe -s "<COLE AQUI O REQUEST URL DO SWAGGER>" -o pncp-contratos.json
   ```
4. **Anote:**
   - Quais parâmetros existem e quais são obrigatórios (datas? formato `aaaammdd`? página? tamanho?).
   - **Existe filtro por município (código IBGE)?** Se só houver filtro por **CNPJ do órgão**, o desenho
     muda: será preciso cadastrar o CNPJ da prefeitura em cada fonte do programa.
   - Os nomes dos campos do fornecedor, do valor, da data e do órgão na resposta.
   - Limite de itens por página e se há limite de requisições.

> Um palpite de URL, **só como ponto de partida** (confirme no Swagger):
> `https://pncp.gov.br/api/consulta/v1/contratos?dataInicial=20260301&dataFinal=20260325&pagina=1`

## 4. IBGE
Município pelo código ✅ (formato da documentação de localidades):
```
curl.exe -s "https://servicodados.ibge.gov.br/api/v1/localidades/municipios/3106200" -o ibge-municipio.json
```
População estimada ⚠️ **palpite** (confirme a tabela/variável em <https://servicodados.ibge.gov.br/api/docs/agregados>):
```
curl.exe -s "https://servicodados.ibge.gov.br/api/v3/agregados/6579/periodos/-1/variaveis/9324?localidades=N6[3106200]" -o ibge-populacao.json
```
Se não funcionar, procure no site da API de agregados a pesquisa "Estimativas de População" e anote o
número do agregado e da variável.

## 5. CEIS / CNEP (sanções) ⚠️ onde baixar a confirmar
- Abra <https://portaldatransparencia.gov.br/download-de-dados> e procure **CEIS** e **CNEP**
  (a página de despesas fica em `/download-de-dados/despesas`; a de sanções deve seguir o mesmo padrão).
- Baixe o CSV, **não commite o arquivo inteiro**: guarde só as 20 primeiras linhas em
  `ceis-amostra.csv` (`Get-Content ceis.csv -TotalCount 20 > ceis-amostra.csv` no PowerShell).
- **Anote:** nomes das colunas, separador, codificação, e quais colunas dizem o CNPJ, as datas de
  início e fim da sanção e o órgão sancionador.
- Alternativa de terceiros (não oficial): <https://opensanctions.org/datasets/br_ceis>.

## 6. Portal de BH (opcional)
Veja <https://ckan.pbh.gov.br> e anote o endereço do CSV de despesas orçamentárias mais recente.

## O que mandar de volta para a sessão
Commitar os arquivos desta pasta e escrever, em `docs/amostras/ACHADOS.md`, em poucas linhas, o que
foi **diferente do esperado** em cada fonte (campo com outro nome, filtro que não existe etc.).
