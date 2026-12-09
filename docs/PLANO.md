# Plano de evolução: cruzar dados, mostrar melhor e refinar

Este documento reúne tudo que foi pesquisado e pensado para a próxima etapa do projeto. Ele foi
escrito para ser lido por uma pessoa **ou por uma nova sessão do Claude** que não viu a conversa
anterior. Para começar a trabalhar, leia primeiro o [`PROXIMA_SESSAO.md`](PROXIMA_SESSAO.md).

**Legenda de confiança** (usada em todo o documento):

| marca | significa |
|---|---|
| ✅ | confirmado (testado aqui ou lido em fonte oficial) |
| ⚠️ | **a confirmar**: veio de busca, site de terceiros ou memória; confirme antes de codar |
| ❌ | pesquisado e **não encontrado** |

---

## 1. Onde estamos

O projeto lê diários oficiais **municipais** (do [Querido Diário](https://queridodiario.ok.org.br/)),
separa cada diário em atos, extrai fatos (datas, valores, CNPJs, normas) e analisa por regra, sem IA.
Há duas interfaces sobre o mesmo núcleo: o painel web e a janela JavaFX.

| já existe | detalhe |
|---|---|
| Pipeline | Limpeza, fragmentação em atos, extratores, portão (aceito/duvidoso/rejeitado) |
| Análise | Contratos por CNPJ, grafo de normas, interpretação em frases, leitura de cada ato |
| Janela JavaFX | 8 telas em MVC com FXML, tema claro/escuro (AtlantaFX), detalhe do ato com a prova de cada fato |
| Empresas | Validação de CNPJ, ficha da Receita via BrasilAPI com cache no SQLite, coluna de sinais |
| Banco | SQLite (`dados/saida/diarios.db`) com atos, contratos, relações e cache de empresas |
| Qualidade | 57 testes JUnit 5, rodando no GitHub Actions |
| Pacote | Zip portátil para Windows (Java embutido com JavaFX), montado por script |

**Dados reais de teste:** diários de Belo Horizonte (25/03/2026), Recife (29/09/2026, com edição
extra) e Aracaju (recusado: PDF escaneado), em `dados/diarios/`.

### Limites conhecidos (importam para o que vem a seguir)

1. **Falsos positivos de contrato** (descrição de antes da correção de 02/12/2026; ver Fase A). Nem todo "CNPJ com valor ao lado" é contrato. Exemplo real:
   no diário de BH, o ato "Extrato do Quinto Termo Aditivo" tem 4.583 caracteres e, ao que tudo indica
   (hipótese, **não verificada a fundo**), inclui texto de outro ato, a inscrição de uma associação; o
   programa pareou o CNPJ da associação com `R$ 145,00` (que parece ser valor por hora de outro
   contrato). O painel já avisa isso ("Nem todo CNPJ com valor ao lado é um contrato"), mas não
   mede quanto erra. **Cruzar com outra fonte sem medir isso primeiro gera divergências falsas.**
2. **O nome da empresa vem sujo** em parte dos casos (`(nao identificada)`, `Item 01`).
3. **Só o texto dos diários**: PDF escaneado é recusado (sem OCR).
4. **Não foi testado** em Windows real, nem contra a BrasilAPI real (ver seção 9).

---

## 2. Fontes de dados para cruzar

| fonte | o que traz | chave de cruzamento | acesso | verificação |
|---|---|---|---|---|
| **Diários (Querido Diário)** | atos municipais | município (código IBGE), CNPJ, valor, data | API pública | ✅ em uso |
| **BrasilAPI / Receita** | ficha da empresa, situação, abertura, capital, sócios (QSA) | CNPJ | pública, sem chave | ✅ endpoint · ⚠️ nomes exatos dos campos |
| **PNCP** (Portal Nacional de Contratações Públicas) | contratos e licitações de todos os entes | CNPJ do fornecedor, código IBGE do município, datas | API de consulta pública | ✅ existe e é pública · ⚠️ nomes dos parâmetros e dos campos |
| **CEIS / CNEP** (sanções, Portal da Transparência) | empresas impedidas/inidôneas e punidas | CNPJ + datas da sanção | download de dados e API | ⚠️ link de download não confirmado · API exige chave gov.br |
| **IBGE** (localidades, população) | nome, UF, população do município | código IBGE | API aberta | ✅ localidades · ⚠️ endpoint de população |
| **Portais municipais** (ex.: CKAN de BH) | despesas em CSV | varia por município | CSV | ✅ BH tem CSV de despesas · ❌ API e contratos em arquivo |
| **Portal da Transparência federal** | dados federais (repasses, convênios) | CNPJ / código IBGE | API com chave | ⚠️ cobertura municipal não confirmada |

Links de referência no fim deste arquivo (seção 11).

**Importante sobre o PNCP:** a [documentação interativa (Swagger)](https://pncp.gov.br/api/consulta/swagger-ui/index.html)
e o manual listam "Consultar Contratos por Data de Publicação", mas **os nomes dos parâmetros e dos
campos da resposta não foram confirmados**. A primeira tarefa na máquina de vocês é salvar uma
resposta real (ver [`amostras/README.md`](amostras/README.md)) e só então escrever o cliente.

---

## 3. Cruzamentos propostos

Cada cruzamento diz **que pergunta responde**, **como funciona**, **o que mostrar** e, como em todo o
projeto, **o que ele não prova**.

### C1. Diário × PNCP ("o que foi publicado aparece nos dois lugares?")
- **Pergunta:** os contratos que o município publicou no diário estão no PNCP? E o contrário?
- **Como:** para um município e um período, buscar os contratos no PNCP (filtro por código IBGE e
  datas) e casar com os contratos do diário por **CNPJ + valor (com tolerância) + data próxima**.
- **Tela:** "Conferência com o PNCP": três listas (nos dois / só no diário / só no PNCP) e um resumo
  ("X de Y contratos do diário foram encontrados no PNCP").
- **O que não prova:** divergência pode ser atraso de publicação, formato diferente (extrato de
  aditivo ≠ contrato), valor global vs. parcial, ou **erro de extração nosso**. Cada linha explica
  as causas possíveis.
- **Dependência forte:** medir a precisão do extrator antes (seção 5.1).
- **Esforço:** alto. **Risco:** médio (API real não testada).
- **Diferencial:** na pesquisa feita **não foi encontrado** projeto que faça exatamente este
  cruzamento (a busca foi limitada).

### C2. Fornecedor × sanções (CEIS/CNEP)
- **Pergunta:** a empresa contratada estava impedida de contratar com o poder público?
- **Como:** baixar a lista de sanções (⚠️ confirmar onde/como: página de download do Portal da
  Transparência; o OpenSanctions mantém uma cópia do CEIS em CSV, como alternativa) e cruzar por CNPJ,
  **considerando as datas**: sanção vigente na data do contrato é diferente de sanção posterior.
- **Tela:** sinal na ficha da empresa ("Constava no CEIS na data do contrato") com a data e o órgão
  sancionador.
- **O que não prova:** a sanção pode ter alcance restrito (ex.: só um órgão ou ente). Mostrar o
  "abrangência" da sanção quando existir no dado.
- **Esforço:** médio. **Risco:** baixo a médio (depende de achar o arquivo certo).

### C3. Sócios em comum entre fornecedores
- **Pergunta:** fornecedores diferentes têm os mesmos sócios?
- **Como:** o QSA (quadro de sócios) vem na resposta da BrasilAPI (⚠️ confirmar campos). Guardar
  nome do sócio + CPF mascarado, e procurar coincidências entre fornecedores **do mesmo município**.
- **Tela:** na ficha, "Compartilha sócios com: ..." e, no grafo, arestas entre empresas.
- **O que não prova:** a literatura trata sócio em comum como **gatilho de investigação, nunca
  prova de conluio**; há decisões do TCU e de tribunais estaduais nesse sentido. O texto do sinal
  deve dizer isso.
- **Privacidade:** nomes de sócios são pessoas físicas. Mostrar só o nome da **empresa** com a qual
  há coincidência, e a quantidade; nome do sócio apenas sob clique, ou não mostrar (decisão do grupo).
- **Esforço:** médio. **Risco:** médio (campos do QSA a confirmar; homônimos).

### C4. Fornecedor em vários municípios (cruzamento interno)
- **Pergunta:** a mesma empresa vende para outros municípios que também estão no acervo?
- **Como:** só precisa dos dados que já existem (CNPJ em mais de um município). Sem API nova.
- **Tela:** na ficha da empresa: "Também aparece em: Recife (2 contratos, R$ ...)".
- **Esforço:** baixo. **Risco:** baixo. **Boa primeira entrega.**

### C5. Município × IBGE
- **Pergunta:** o gasto é grande ou pequeno **para o tamanho da cidade**?
- **Como:** população do município (⚠️ endpoint do IBGE a confirmar; a API de localidades está
  confirmada, a de estimativas de população não) para calcular gasto por habitante e comparar
  municípios.
- **Tela:** página do município e comparativo ("R$ por habitante contratado no período").
- **O que não prova:** o período de dias de diários coletados varia por município; só comparar com
  a mesma janela de datas. Avisar a cobertura.
- **Esforço:** baixo a médio.

### C6. Regras de dispensa e fracionamento (Lei 14.133/2021)
- **Pergunta:** o contrato fica logo abaixo do limite de dispensa? O mesmo fornecedor recebeu vários
  contratos pequenos, somando acima do limite, em pouco tempo?
- **Como:** extrair a **modalidade** do texto (dispensa, inexigibilidade, pregão... já há uma lista em
  `LeituraDoAto`) e aplicar regras sobre valor e janela de tempo.
- **Limites (art. 75):** ⚠️ segundo site especializado, em 2026 (Decreto 12.807/2025): obras e
  serviços de engenharia **R$ 130.984,20** e outros serviços e compras **R$ 65.492,11**; em 2025
  eram R$ 125.451,15 e R$ 62.725,59. **Conferir o Anexo do decreto no Planalto antes de usar**, e
  guardar os limites **por ano** (a atualização é anual) em arquivo de configuração, não no código.
- **O que não prova:** valor abaixo do limite é a regra do dia a dia; fracionamento é conceito
  jurídico com análise do conjunto da despesa. O sinal diz "vale olhar", só isso.
- **Esforço:** médio. **Risco:** baixo (offline), mas exige extrair modalidade com boa precisão.

### C7. Ato × norma × contrato (interno)
- Ligar, na tela, os contratos aos atos normativos que os autorizam (o grafo de normas já existe).
  Exemplo: "este contrato foi prorrogado por tal termo aditivo; este decreto alterou tal portaria".
- **Esforço:** médio. Útil para "trazer mais descrição" (seção 4).

**Ordem sugerida:** C4 → C6 → C5 → C2 → C1 → C3. Os primeiros não dependem de API nova.

---

## 4. Como mostrar na tela: mais riqueza e mais descrição

Princípio: **cada número deve poder ser explicado**. O projeto já faz isso com a prova de cada fato.
A ideia é levar o mesmo para as telas novas.

### 4.1 Telas novas
1. **Página do município** (visão geral): contratado no período, por habitante (C5), nº de diários e
   cobertura de datas, calendário de publicações, modalidades (barra: dispensa / pregão / outras),
   maiores fornecedores, sinais agregados.
2. **Página da empresa** (evolução da aba Empresas): ficha + **linha do tempo dos contratos** +
   "também aparece em" (C4) + sanções (C2) + sócios em comum (C3) + sinais.
3. **Conferência com o PNCP** (C1).
4. **Linha do tempo** do município: contratações por dia/semana (LineChart), com marcação dos dias
   sem diário coletado.
5. **Grafo visual** (Canvas): normas (quem altera quem) e, separado, fornecedores ↔ municípios.
   Não usar o visualizador do GraphStream: está parado desde 2020. Desenhar à mão é mais fácil de
   defender na arguição.
6. **Radar**: lista única de todos os sinais, ordenada por gravidade, com filtro por tipo e
   município; cada linha abre o ato de origem (como no Jarbas, do Serenata de Amor).

### 4.2 Mais descrição, em linguagem simples
- **Glossário embutido**: dispensa, inexigibilidade, termo aditivo, apostila, extrato, ata de
  registro de preços, empenho, CNAE, capital social... Um ícone "?" ao lado do termo abre uma
  explicação curta (Tooltip/Popover do JavaFX/AtlantaFX). Guardar em um arquivo de recurso
  (`glossario.properties`) para o grupo editar sem mexer em código.
- **"Entenda este número"**: botão em cada cartão que mostra a conta ("R$ 7,0 mi = soma de 3
  fornecedores: ... / total R$ 9,3 mi = 75%").
- **Descrição do contrato ampliada** (`LeituraDoAto`): extrair do texto **objeto**, **modalidade**,
  **vigência** (início/fim), **órgão/secretaria** e **valor global vs. mensal**, e montar uma frase
  tipo: *"Prorroga por 12 meses (23/03/2026 a 22/03/2027) o contrato de prestação de serviços de ...,
  com a empresa X, no valor de R$ ..."*.
- **Chips e cores** com o mesmo significado em todo lugar (já feito: verde/amarelo/vermelho).
- **Estado vazio e erro com explicação**: "não consultada", "BrasilAPI fora do ar", "sem dados no
  período". Nunca tela em branco.
- **Cobertura sempre visível**: "dados de 11/03 a 29/09, 2 municípios, 1 diário recusado". Evita
  conclusão errada sobre período não coberto.

### 4.3 Refino visual
- Ordenação e filtro por clique de coluna em todas as tabelas (já ordenável; falta filtro).
- Gráficos com rótulos de valor nas barras e tooltip; mesma paleta em tudo.
- Atalhos de teclado (Ctrl+1..7 para as telas, Ctrl+F para buscar).
- Janela responsiva: testar em 1366×768 (notebook comum).
- Acessibilidade: não depender só de cor (já há texto junto do chip).

### 4.4 Esboços

**Conferência com o PNCP**
```
┌─ Belo Horizonte · 01/03 a 25/03/2026 ───────────────────────────────┐
│  Contratos no diário: 12     Encontrados no PNCP: 9 (75%)           │
│                                                                     │
│  [ Nos dois (9) ] [ Só no diário (3) ] [ Só no PNCP (5) ]           │
│                                                                     │
│  Só no diário                                                       │
│  ─────────────────────────────────────────────────────────────────  │
│  ACME LTDA   12.345.678/0001-90   R$ 154.062,50   25/03             │
│  ⓘ Pode ser: atraso no PNCP · extrato de aditivo (não é contrato)   │
│     · valor global diferente · erro de leitura do programa          │
└─────────────────────────────────────────────────────────────────────┘
```

**Página da empresa**
```
 ACME LTDA                      [ATIVA] [CNPJ válido] [Sem sanção]
 12.345.678/0001-90 · aberta em 03/2019 (7 anos) · MEI → ME · Belo Horizonte/MG

 Contratado no período: R$ 154.062,50 em 1 contrato
 ── linha do tempo ───────────────────────────────────────────────────
 também aparece em: Recife (2 contratos, R$ 90.000,00)
 compartilha sócios com: BETA SERVICOS LTDA  ⚠ (sinal, não prova)

 Sinais de atenção (2)  · cada um explica o que NÃO prova
```

---

## 5. Qualidade dos dados (fazer **antes** dos cruzamentos)

### 5.1 Avaliação com gabarito
- Marcar à mão uns **30 a 50 atos** (diário e posição) dizendo: é contrato? qual o CNPJ da
  contratada? qual o valor global? qual a modalidade?
- Guardar em `src/test/resources/gabarito.csv` e criar um teste que calcula **precisão e revocação**
  de cada extrator e do `PainelContratos`, com limite mínimo (o teste falha se a qualidade piorar).
- Responde à pergunta de arguição "como você sabe que o programa acerta?" **com número**, e fornece o
  ruído esperado antes de cruzar com o PNCP.

### 5.2 Corrigir falsos positivos conhecidos
- Pareamento CNPJ↔valor em atos que **incluem texto de outro ato** (fragmentação deixou um ato muito
  longo). Investigar `Fragmentacao` e `PainelContratos`; começar pelo caso de `R$ 145,00`.
- Exigir contexto de contratação perto do valor (palavras como "valor global", "contrato", "preço")
  e descartar valor por hora ou unitário quando o texto indicar.
- Melhorar o **nome da contratada** (`(nao identificada)`, `Item 01`): usar a razão social da Receita
  como nome canônico quando houver ficha.

### 5.3 Novos extratores (cada um é uma classe filha de `Extrator`, como o Exercício A)
Modalidade, objeto, vigência, número do contrato, órgão. Todos com teste e entrada no gabarito.

---

## 6. Refino de código e engenharia

| item | por que | custo na arguição |
|---|---|---|
| Dividir `Aplicacao` (processar / coletar / histórico / threads) e usar `ExecutorService` no lugar de `Thread` + `volatile` | classe faz coisa demais (16 `synchronized`) | **alto** (zona vermelha) |
| Arquivo de configuração (`dados/config.properties`): URLs das APIs, limites por ano, pausas, porta | hoje há constantes espalhadas | baixo |
| Verificar se `Principal.java` (486 linhas, 123 `println`), `etapas/PaginaHtml` e `etapas/Visualizador` ainda são usados; **apagar o que sobrou** | parecem sobras do menu de terminal e do HTML estático | baixo |
| Unificar acentuação: textos da `Interpretacao` e do painel web estão **sem acento**; os novos da janela têm | inconsistência visível | baixo |
| `Banco`: migrações de esquema (versão do banco) | hoje só `CREATE TABLE IF NOT EXISTS` | médio |
| Log com `java.util.logging` no lugar de `System.out` | já há `println` em `Aplicacao` e `Fontes` | baixo |
| Interface `FonteExterna` para BrasilAPI, PNCP, CEIS, IBGE (mesmo padrão: URL base injetável, pausa, cache, `ColetaException`) | evita 4 clientes diferentes | médio |
| Cache genérico no banco (tabela `cache_http`: url, json, quando) em vez de uma tabela por API | simplifica | baixo |
| Sinais: passar a `SinaisDaEmpresa` a ler limites de configuração e virar uma lista de regras (`Regra` com `avaliar`) | facilita adicionar C2, C3, C6 | médio |
| Testes: acrescentar teste de interface mínimo (cria a `Janela` em modo headless não existe no OpenJFX padrão; manter as capturas manuais) | — | — |

Padrões que **já funcionam bem** e devem ser repetidos: URL base injetável + servidor HTTP local nos
testes; JSON de exemplo escrito à mão, marcado como "formato real a confirmar"; leitura tolerante
(campo ausente vira vazio); cache no banco; consulta só ao clicar.

---

## 7. Entrega e operação

- **Pacote para Windows pelo GitHub Actions.** O script `codigo/empacotar/montar-pacote-windows.sh`
  só roda em Linux/macOS/WSL/Git Bash. O workflow `.github/workflows/empacotar.yml` (manual) roda o
  script no GitHub e publica o zip como *artifact*, então qualquer pessoa baixa o pacote pela aba
  Actions. ⚠️ **Ainda não foi executado no GitHub**; se falhar, corrigir o workflow.
- **Versões:** o pacote usa JDK/JavaFX 21.0.5; o `pom.xml` usa JavaFX 21.0.5. Se subir uma, subir a outra.
- **Tamanho:** ~65 MB; não commitar o zip.
- **Release:** quando estiver estável, criar uma *Release* no GitHub com o zip para o professor baixar.

---

## 8. Preparo da arguição (itens novos)

Cada novidade vira pergunta. Para cada uma, manter no `codigo/PREPARO_ARGUICAO.md`: o que faz, por que
foi feito assim, limite e exercício. Sugestão de **narrativa** de apresentação:

1. Problema: diário oficial é texto bagunçado; ninguém lê.
2. Solução: ler por regra, com **prova de cada fato** (sem IA que erra sem avisar).
3. Cruzar com outras fontes oficiais (Receita, PNCP, sanções) para dar contexto.
4. **Sinais de atenção, não acusações**: cada um diz o que não prova.
5. Quanto acerta: **número do gabarito**.

Demonstração de 3 minutos: abrir Resumo → ato com prova → empresa com ficha e sinais → conferência
com o PNCP → gabarito.

Itens da "zona vermelha" que cada ideia nova adiciona: `ExecutorService` (se dividir `Aplicacao`),
`record` (se usar), streams, Lucene (se entrar), HTTP assíncrono. Preferir o que o grupo consegue
explicar sem olhar.

---

## 9. O que ainda **não foi verificado** (leia antes de confiar)

1. **BrasilAPI real**: só testada contra um servidor local com JSON escrito à mão. Confirmar os nomes
   dos campos (`razao_social`, `descricao_situacao_cadastral`, `data_inicio_atividade`,
   `cnae_fiscal_descricao`, `descricao_porte`, `capital_social`, `qsa`).
2. **Windows real**: o `ABRIR_JANELA.bat` com o Java de Windows nunca foi executado. Tudo foi
   validado com Java de Linux usando os mesmos jars.
3. **PNCP**: parâmetros e campos de resposta (ver `amostras/README.md`).
4. **CEIS/CNEP**: onde baixar e o formato do CSV.
5. **IBGE**: endpoint de estimativa de população.
6. **Limites de dispensa de 2026**: conferir o Anexo do Decreto 12.807/2025.
7. **GitHub Actions de empacotamento**: o workflow nunca rodou.
8. A coleta online do Querido Diário **funcionou em sessões anteriores do grupo** (há diários de
   Recife baixados). Em 09/12/2026 foi testada também no desenvolvimento: baixou a edição de Recife
   de 20/10/2026.

---

## 10. Roadmap em fases (com critério de aceite)

### Fase A: base confiável (1 a 2 semanas de trabalho)
- [x] Gabarito de 30+ atos e teste de precisão/revocação (5.1). **Aceite:** teste com limites; número no README. (Falta o grupo conferir o gabarito.)
- [x] Corrigir o falso positivo do `R$ 145,00` (5.2). **Aceite:** teste novo com o trecho real.
      Causa: `RESOLUÇÃO` com acento não era reconhecida como título. Apareceram e foram corrigidos dois
      falsos positivos maiores (R$ 4,2 milhões e R$ 1,4 milhão), pareados através do fecho de uma publicação.
- [x] Coletar amostras reais das APIs (ver `amostras/ACHADOS.md`; CEIS e portal de BH não coletados).
- [ ] Rodar o pacote no Windows e registrar o resultado.
- [ ] Arquivo de configuração e limpeza de código morto (seção 6, itens baratos).

### Fase B: cruzamentos sem API nova + descrição (C4, C6, C5)
- [ ] C4: "também aparece em" na ficha da empresa.
- [ ] Extratores de **modalidade, objeto e vigência** + leitura ampliada do contrato (4.2).
- [ ] C6: sinais de dispensa/fracionamento com limites por ano em configuração.
- [ ] Glossário embutido (4.2).
- [ ] C5: IBGE, gasto por habitante, página do município.

### Fase C: cruzamentos com fontes externas (C2, C1, C3)
- [ ] Interface `FonteExterna` + cache genérico (seção 6).
- [ ] C2: sanções CEIS/CNEP.
- [ ] C1: conferência com o PNCP (cliente, casamento, tela).
- [ ] C3: sócios em comum (com decisão de privacidade).

### Fase D: acabamento e apresentação
- [ ] Radar único de sinais, linha do tempo e grafo visual.
- [ ] Relatório em PDF (OpenPDF ou PDFBox), com resumo, sinais e tabela de contratos.
- [ ] Busca com Lucene (analisador de português) e monitores por tema.
- [ ] Atualizar `PREPARO_ARGUICAO.md`, README e a narrativa de apresentação.
- [ ] Release no GitHub com o zip.

---

## 11. Perguntas para o professor

1. Integração com serviço oficial externo (PNCP, Receita) **conta como "aplicação nova"**?
2. O JavaFX é obrigatório (confirmado pelo grupo). Falta saber: o painel no navegador também é avaliado?
3. Há limite de bibliotecas ou alguma que ele queira ver (ou evitar)?
4. Mostrar nome de sócios (pessoas físicas) é aceitável no trabalho, ou só dados de empresa?
5. Quanto vale a parte de "explicar o código" em relação ao produto final?

---

## 12. Fontes consultadas

- Querido Diário: <https://queridodiario.ok.org.br/> · documentação <https://docs.queridodiario.ok.org.br/en/latest/>
- PNCP: [manual da API de consultas](https://www.gov.br/pncp/pt-br/acesso-a-informacao/manuais/ManualPNCPAPIConsultasVerso1.0.pdf) ·
  [Swagger de consulta](https://pncp.gov.br/api/consulta/swagger-ui/index.html) · [manual de integração](https://pncp.gov.br/manual/pt-br/latest/index.html)
- BrasilAPI: <https://brasilapi.com.br/docs>
- Portal da Transparência / Conecta gov.br: <https://www.gov.br/conecta/catalogo/apis/> · sanções (CEIS/CNEP) em
  [OpenSanctions](https://opensanctions.org/datasets/br_ceis) (cópia de terceiros)
- IBGE, API de localidades: <https://servicodados.ibge.gov.br/api/docs/localidades>
- Belo Horizonte, transparência: <https://prefeitura.pbh.gov.br/transparencia> · dados abertos <https://ckan.pbh.gov.br>
- Lei 14.133/2021 e atualização de valores: [Decreto 12.807/2025 (Planalto)](https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2025/decreto/d12807.htm)
- Sinais de risco em licitações: [OCP: Cardinal](https://www.open-contracting.org/2024/06/12/cardinal-an-open-source-library-to-calculate-public-procurement-red-flags/) ·
  [guia de red flags](https://open-contracting.org/redflags) ·
  [Transparência Brasil/DNIT](https://www.gov.br/dnit/pt-br/assuntos/integridade/coordenacao-geral-de-integridade/MetodosDetecodeFraude.pdf)
- Projetos parecidos: [Serenata de Amor](https://www.github.com/okfn-brasil/serenata-de-amor) ·
  [Diário do Clima](https://ijnet.org/ru/node/11459) · [Licinexus MCP](https://github.com/Licinexus/licinexus-mcp) ·
  [Licita Aberta (TCC IFPB)](https://repositorio.ifpb.edu.br/bitstream/177683/4382/1/Amanda%20Ferreira%20da%20Silva%20Alves%20-%20TCC.pdf)
- Pesquisa acadêmica em diários oficiais: [TCU](https://revista.tcu.gov.br/ojs/index.php/sifap/article/download/2474/2133/7249) ·
  [UnB (NER em diários)](https://bdm.unb.br/bitstream/10483/39229/1/2023_ViniciusAraujoPeres_tcc.pdf)
- Temas JavaFX: [AtlantaFX](https://mkpaz.github.io/atlantafx/getting-started)
