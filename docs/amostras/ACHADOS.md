# O que as respostas reais mostraram (coletadas em 02/12/2026)

Os arquivos foram **encurtados** (poucos itens) e **limpos**: nome e documento de sócio, e-mail,
telefone, endereço de rua e o nome do usuário que publicou no PNCP viraram `(removido)` ou `null`.
Os nomes dos campos são os originais.

## BrasilAPI (`brasilapi-cnpj*.json`) ✅
- Existem: `razao_social`, `nome_fantasia`, `descricao_situacao_cadastral`, `data_inicio_atividade`,
  `cnae_fiscal_descricao`, `porte`, `capital_social`, `municipio`, `uf`, `qsa`.
- **Diferença:** não veio `descricao_porte`; o texto está em `porte`. `Empresa.java` já cai em
  `porte`, então não precisa mudar.
- Útil para depois: `codigo_municipio_ibge`.
- No `qsa`, cada sócio traz `nome_socio` e `cnpj_cpf_do_socio` (CPF já mascarado pela fonte).
  Atenção: o programa guarda o JSON **inteiro** no cache do banco, inclusive o `qsa`.

- O CNPJ `39316457000145`, sugerido no README como "fornecedor real", **não é fornecedor**: era um
  falso positivo do programa (a empresa aparece numa notificação). Serve só como exemplo de formato.

## PNCP (`pncp-contratos.json`) ✅
Endereço: `https://pncp.gov.br/api/consulta/v1/contratos`
(descrição da API em `https://pncp.gov.br/api/consulta/v3/api-docs`).

| parâmetro | obrigatório | observação |
|---|---|---|
| `dataInicial`, `dataFinal` | sim | `aaaammdd`; filtram pela data de **publicação** no PNCP |
| `pagina` | sim | começa em 1 |
| `tamanhoPagina` | não | mínimo **10**, máximo 500 |
| `cnpjOrgao` | não | CNPJ do órgão contratante |
| `codigoUnidadeAdministrativa`, `usuarioId` | não | |

- **Diferença importante:** **não há filtro por município (código IBGE)**. Para o cruzamento C1 é
  preciso cadastrar o CNPJ da prefeitura (e dos fundos e autarquias) de cada fonte. A resposta traz
  `unidadeOrgao.codigoIbge`, que serve para conferir.
- Prefeitura de BH: `cnpjOrgao=18715383000140`, de 20/03 a 31/03/2026 devolveu 55 registros. Vários
  fornecedores têm CNPJ que também aparece no diário de BH de 25/03.
- A lista mistura `Contrato (termo inicial)` e `Empenho` (campo `tipoContrato`).
- Campos para o casamento: `niFornecedor`, `tipoPessoa` (`PF` traz CPF e nome: mascarar),
  `nomeRazaoSocialFornecedor`, `valorGlobal`, `valorInicial`, `valorParcela`, `dataAssinatura`,
  `dataPublicacaoPncp`, `dataVigenciaInicio`, `dataVigenciaFim`, `objetoContrato`, `processo`.
- Paginação: `totalRegistros`, `totalPaginas`, `numeroPagina`, `paginasRestantes`.
- A consulta de BH levou **24 s**: o cliente precisa de um tempo limite folgado (60 s ou mais).

## IBGE ✅
- Localidades: `/api/v1/localidades/municipios/{codigo}` funciona.
- População: o palpite do README estava certo (agregado **6579**, variável **9324**, período `-1`).
  Para BH veio o ano 2026: 2.415.451 pessoas. A população vem como **texto**.
- Com `curl`, use `-g`, senão os colchetes de `N6[...]` dão erro.

## Querido Diário ✅
- Mesmo formato que o programa já usa (`gazettes[].txt_url`). Há também `edition` e
  `is_extra_edition`.

## Não coletado
- CEIS/CNEP e portal de BH.
