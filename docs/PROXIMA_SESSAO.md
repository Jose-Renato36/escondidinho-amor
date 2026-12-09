# Para a próxima sessão (leia isto primeiro)

Este arquivo é o ponto de partida de quem continuar o trabalho, seja uma pessoa ou uma nova sessão do
Claude Code rodando na máquina do grupo. O plano completo está em [`PLANO.md`](PLANO.md).

## 1. Estado em uma frase
A janela JavaFX, o banco SQLite, a aba Empresas (BrasilAPI com cache), os sinais de atenção, os 29
testes e o pacote portátil para Windows estão prontos e na branch `claude/adoring-carson-hqanl6`.

**Em 02/12/2026**, numa máquina Windows com internet: testes passando, janela e BrasilAPI reais
funcionando, amostras das APIs coletadas (`amostras/ACHADOS.md`) e a primeira parte da Fase A feita
(gabarito e correção dos falsos positivos). Esse trabalho está na branch `fase-a/base-confiavel`.
Depois disso a janela foi redesenhada com foco em usabilidade e a leitura de contratos melhorou
(precisão, revocação e valor 24/24 no gabarito, o que **não** vale para diário novo), e o programa
ficou mais rápido e leve, com filtro por estado, município e período.
**Falta:** o grupo conferir o gabarito, medir a precisão em diários novos e testar o pacote para
Windows.

**Teste com a internet** (09/12/2026): a coleta do programa baixou a edição de Recife de 20/10/2026
(86 KB, sem falhas) e a BrasilAPI respondeu a uma consulta. Nesse diário, que as regras nunca tinham
visto, saíram 2 contratações com CNPJ e valor certos; os outros 4 CNPJs do texto não pareceram ser
contratação (conferência rápida: o grupo deve rever). Um nome não foi lido, o de um MEI, e a regra
foi corrigida depois. É um diário só: indício, não medida. Como ele serviu para corrigir uma regra,
não vale mais como "diário novo". Ele não foi acrescentado a `dados/diarios`.

**Alinhamento com os slides da 2ª unidade** (09/12/2026): feito. Janela, filtros e as oito telas em
MVC com FXML; dinheiro em `BigDecimal` (só o SQLite guarda `REAL`, para os gráficos); getters de
coleções só de leitura; construtores do `modelo/` validam; declarações por interface (`List`, `Map`,
`Set`); fila (`ArrayDeque`) na busca. **Falta o grupo estudar o código novo** (PREPARO_ARGUICAO).

**O JavaFX é obrigatório no trabalho** (informado em 02/12/2026): a janela é a interface principal.
O navegador é uma segunda forma de ver os mesmos dados e deve ficar com as mesmas telas.

## 2. Preparar a máquina
- JDK **17 ou mais novo** (`java -version`) e Maven 3.9+ (`mvn -v`). O IntelliJ já traz o Maven.
- Clonar e entrar na branch:
  ```
  git clone https://github.com/Jose-Renato36/escondidinho-amor.git
  cd escondidinho-amor
  git checkout claude/adoring-carson-hqanl6
  ```
- Rodar os testes (esperado: **57 testes, 0 falhas**):
  ```
  cd codigo
  mvn test
  ```
- Abrir a janela: `mvn javafx:run` (ou, no IntelliJ, rodar `diarios.desktop.Abrir`).
- Abrir o painel web, na raiz do repositório: `mvn -f codigo/pom.xml compile exec:java` (classe
  `diarios.servidor.Servidor`, abre `localhost:8080`).

> Os testes leem `dados/diarios/` na **raiz do repositório** (o surefire já está configurado para isso).
> O programa grava `dados/saida/diarios.db` e `dados/estado/*`, que não vão para o git (`.gitignore`).

> **Regra do professor:** o código não pode ter **nenhum comentário**. Não acrescentar comentário em
> `.java`, `.fxml`, `.css`, `.js`, `pom.xml` nem scripts. Explicação vai nos guias `.md`. Em 09/12/2026
> saíram os comentários, o menu de terminal (`Principal`, `PaginaHtml`, `Visualizador`, `Relatorio`) e
> o que só ele usava.

## 3. Primeiras tarefas (nesta ordem)
1. **Conferir o que nunca foi testado** (cada item é rápido):
   - [x] `mvn javafx:run` abre a janela? As 7 telas carregam? O modo escuro funciona?
         (Lia a pasta errada e abria vazia; corrigido no `pom.xml`.)
   - [x] Na aba **Empresas**, clicar em um fornecedor com CNPJ válido e em *Consultar na Receita*:
     funciona com a BrasilAPI real? Os campos aparecem (razão social, situação, abertura, capital)?
     Se algum campo vier vazio, **salvar a resposta** (item 2) e ajustar `Empresa.java`.
   - [ ] Pacote para Windows: baixar o artifact do workflow *empacotar* (aba Actions) ou montar com o
     script, extrair e abrir `ABRIR_JANELA.bat`. Anotar o resultado, inclusive mensagens de erro.
   - [x] Coleta online: download completo visto em 09/12/2026, com Recife, chamando a coleta pelo
         código. Falta só repetir pelo botão *Buscar diários agora* da tela.
         (Em 02/12 a API respondeu, mas não tinha BH depois de 25/03/2026: deu `SEM_EDICAO`.)
2. **Coletar amostras reais das APIs** seguindo [`amostras/README.md`](amostras/README.md) e commitar os
   JSON em `docs/amostras/`. Elas definem o desenho dos clientes do PNCP, do IBGE e do CEIS.
3. **Escolher o ponto de partida do plano**: a recomendação é a Fase A do `PLANO.md` (gabarito e
   correção do falso positivo de `R$ 145,00`), antes de qualquer cruzamento.

## 4. Mapa do código (o que mexer onde)
```
codigo/src/main/java/diarios/
  modelo/        Ato, Fato, Contrato, Diario, Relacao, Achado + enums Decisao, Acao, TipoFato
  etapas/        Limpeza, Fragmentacao, Portao, Ingestao, Extracao
  extratores/    Extrator (abstrata) e as filhas: Valor, Cnpj, Data, Processo, Referencia
  analise/       PainelContratos, EscolhaDoValor, Prova, Rotulos, Visao, Periodo, Fornecedor, GrafoNormas, Interpretacao, LeituraDoAto,
                 SinaisDaEmpresa, Cobertura, Assunto
  coleta/        Coletor (Querido Diário), Fontes, Rodada, Json (Jackson)
  empresas/      Cnpj, Empresa, ClienteBrasilApi, ServicoEmpresas   <- padrão para novas fontes
  persistencia/  Banco (SQLite), ExportadorCsv
  desktop/       Janela, Abrir, Aba e Navegador (interfaces), Acervo, Estilo, Tabelas
                 (estilo.css e glossario.txt)
                 controller/  Janela, Filtros e um por tela; os .fxml em resources/diarios/fxml
  servidor/      painel no navegador (HttpServer do JDK): Servidor, Moldura, Pedido, Contexto, Html e
                 uma classe Pagina por tela (estilo.css e app.js em resources/diarios/web)
codigo/src/test/java/diarios/   Testes, TestesEmpresas, TestesQualidade (gabarito), TestesInterface, TestesFiltros, TestesModelo
codigo/empacotar/               script e atalhos .bat do pacote para Windows
dados/diarios/                  diários reais usados pelos testes
```
O fluxo central está em `Aplicacao.processarPasta()`. Todo cliente de API novo deve seguir o molde de
`empresas/`: URL base injetável pelo construtor, pausa entre chamadas, `ColetaException` com a causa,
leitura **tolerante** do JSON, cache no banco e teste contra um `HttpServer` local.

## 5. Convenções do projeto
- Código e comentários em **português**; poucos comentários, só onde explicam o *porquê*.
- **Todo comportamento novo tem teste** JUnit 5 (arquivos `Testes*.java`, o surefire pega `**/Testes*.java`).
- Comparar enums com `==`. Cuidado: `texto.equals(Decisao.ACEITO)` **compila e é sempre falso**.
- `Banco` é compartilhado entre threads: os métodos públicos são `synchronized`; manter assim.
- Trabalho pesado na janela roda em `Task`; a tela só é alterada na thread do JavaFX.
- Sinais de atenção sempre dizem **o que não provam**. Nunca texto de acusação.
- Textos para pessoas **com acento** e sem código interno: traduza com `Rotulos`. Parte do painel web
  antigo ainda está sem acento.
- Dados pessoais: CPF sempre mascarado (`Privacidade`); nome de sócio de empresa só com decisão do grupo.
- Mensagens de commit descrevem o porquê; commits e PRs só quando o grupo pedir.

## 6. Armadilhas já encontradas
- `java.net.useSystemProxies` e o proxy do ambiente podem atrapalhar chamadas locais em testes;
  os clientes usam `ProxySelector.getDefault()`.
- No Windows, `curl` pode ser alias do PowerShell: use `curl.exe`.
- O Java do pacote é montado com `jlink` e **precisa dos módulos** `java.se`, `jdk.httpserver`,
  `jdk.unsupported`, `jdk.crypto.ec` (HTTPS), `jdk.localedata` (formato pt-BR), `javafx.controls` e `javafx.fxml`.
- O JavaFX avisa "Unsupported JavaFX configuration" quando roda pelo classpath: é só um aviso.
- Se a coleta falhar com `Tunnel failed, got: 403`, é bloqueio de rede (proxy), não bug do programa.

## 7. Decisões pendentes (do grupo)
Ver a seção 11 do `PLANO.md` (perguntas para o professor). Em especial: se integração com PNCP/Receita
conta como "aplicação nova" e se mostrar nome de sócios é aceitável.

## 8. Mensagem sugerida para abrir a próxima sessão
> Estou continuando o projeto de análise de diários oficiais (repositório `Jose-Renato36/escondidinho-amor`,
> branch `claude/adoring-carson-hqanl6`). Leia `docs/PROXIMA_SESSAO.md` e `docs/PLANO.md`. Comece
> rodando `mvn test` em `codigo/` e depois a Fase A do plano: [descreva o que quer]. Já coletei as amostras
> de API em `docs/amostras/` (ou: ainda não coletei, me ajude a coletar). Esta máquina é Windows e tem
> internet, então pode testar a BrasilAPI e o PNCP de verdade.
