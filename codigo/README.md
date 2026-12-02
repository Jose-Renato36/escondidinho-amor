# Diários Oficiais municipais — coleta, leitura e análise

O núcleo (coleta, leitura e análise) usa só o JDK 17+. Bibliotecas, todas baixadas pelo Maven:

| biblioteca | para quê |
|---|---|
| **JavaFX** | a janela desktop |
| **AtlantaFX** | temas claro/escuro da janela |
| **SQLite JDBC** | banco de dados embutido (um arquivo `.db`) |
| **Jackson** | ler o JSON das APIs |
| **JUnit 5** | testes (só no teste) |

O programa sobe um **painel no navegador**, coleta diários oficiais de
municípios brasileiros, separa cada diário em atos individuais, lê o que cada
ato faz e produz informação que **não está escrita em nenhum dos documentos**:

1. quanto cada município contratou, com quem, e quais fornecedores se repetem;
2. um grafo de quais normas foram alteradas, revogadas ou prorrogadas;
3. uma leitura, em português, do que cada ato faz;
4. um relatório do que o programa **não conseguiu ler**, e por quê.

Tudo é **determinístico**: a mesma pasta de diários produz sempre os mesmos
números e as mesmas frases. Nenhuma interpretação usa IA.

---

> **Vai continuar o projeto?** Leia [../docs/PROXIMA_SESSAO.md](../docs/PROXIMA_SESSAO.md) e o
> plano de evolução em [../docs/PLANO.md](../docs/PLANO.md).

> **Quer entender o código?** Leia o [GUIA_DE_ESTUDO.md](GUIA_DE_ESTUDO.md): a ordem
> certa de leitura, com os trechos reais e um plano de estudo.

## Como rodar

### No IntelliJ (recomendado)

1. **File → Open** e escolha a pasta **`projeto-diarios`** (a que tem o `pom.xml`).
2. Se perguntar, escolha **"Open as Project"** / **"Trust Project"**. O IntelliJ
   reconhece o Maven e configura tudo sozinho (espere a barra de progresso
   embaixo terminar).
3. Se aparecer *"Project JDK is not defined"*, clique em **Setup SDK** e escolha
   um JDK 17 ou mais novo.
4. Abra `src/main/java/diarios/desktop/Abrir.java`, clique na setinha ▶ verde ao lado de
   `public static void main` e escolha **Run**. Abre a **janela JavaFX**, que é a interface do
   trabalho.

Para a versão no navegador, que é uma segunda forma de ver os mesmos dados: botão **Abrir no
navegador** na janela, ou rode `diarios.servidor.Servidor` (abre `http://localhost:8080` e começa
a coletar 1 dia para trás em segundo plano).

Para rodar os testes: `mvn test`, ou abra `src/test/java/diarios/Testes.java` e aperte ▶
(são testes **JUnit 5**: 52, sobre os diários reais, mais servidores HTTP locais). Para o menu de terminal: `src/main/java/diarios/Principal.java`.

> Se o IntelliJ marcar o código todo em vermelho, clique com o botão direito
> no `pom.xml` → **Maven → Reload Project**.

### Pelo cmd (sem IntelliJ)

Precisa só do JDK 17+ (`javac -version` para conferir).

```
rodar.bat      abre o painel
testar.bat     roda os testes (no Maven: mvn test)
```

### Pelo Maven (se tiver instalado)

```
mvn -f codigo/pom.xml test                   roda os testes
mvn -f codigo/pom.xml compile exec:java      abre o painel
```

Rode na **raiz do repositório**: o programa lê `dados/` a partir da pasta atual.

```
```

Opções da linha de comando: `--sem-coleta`, `--sem-navegador`, `--porta=9090`.

### A janela desktop (JavaFX)

```
mvn javafx:run          abre a janela
```

No IntelliJ: rode `diarios.desktop.Abrir` (a classe com `main`). No pacote portátil
para Windows: dois cliques em `ABRIR_JANELA.bat`.

| tela | o que se faz |
|---|---|
| **Início** | os números do período; cada um é um botão que leva aos detalhes |
| **Contratos** | busca e filtro; o contrato escolhido mostra o trecho do diário com CNPJ e valor marcados |
| **Empresas** | ficha da Receita, contratos da empresa e sinais de atenção |
| **Atos publicados** | resumo em frase simples, texto original e os dados encontrados |
| **Leis e decretos** | quem altera, revoga ou prorroga qual norma |
| **Gráficos** | barras com o valor escrito, por município e por empresa |
| **Buscar diários** | marcar municípios e baixar publicações novas |
| **Ajuda** | como usar, atalhos (Ctrl+1 a 8, Ctrl+F) e glossário (`glossario.txt`) |

No alto da janela, **estado, município e período** (tudo, dia, semana ou mês) filtram todas as
telas. Só aparecem períodos com diário guardado. Comparar estados significa comparar os municípios
que estão no acervo, não o estado inteiro.

### Desempenho

Medido num acervo de teste de 40 diários (11 MB), num PC de 4 núcleos, antes e depois das
otimizações:

| medida | antes | depois |
|---|---|---|
| primeira leitura | 4,0 s | cerca de 3 s |
| reler a pasta (depois de uma busca) | 2,2 s | 0,3 a 0,5 s |
| pico de memória do Java | 666 MB | cerca de 100 MB |
| memória em uso depois de ler | 80 MB | 47 MB |

O que fez diferença: releitura só dos diários novos, texto bruto liberado da memória, buscas em
tabela de espalhamento no lugar de listas, assunto de cada ato calculado uma vez, gravação no banco
depois de a tela aparecer e o coletor de lixo simples (`-XX:+UseSerialGC`).

Regras de interface que as telas seguem: linguagem comum no lugar de códigos (`Rotulos`), nenhuma
área em branco sem explicação, cor sempre acompanhada de palavra e todo número com um caminho
até a prova.

---

## O painel no navegador

Tem as mesmas telas e o mesmo filtro de estado, município e período da janela. As páginas são
montadas em Java (`servidor/`), sem biblioteca de front-end; o único JavaScript (`app.js`) aplica
o filtro ao escolher numa lista e guarda o modo claro ou escuro.

| página | o que faz |
|---|---|
| **Início** | os números do recorte, valor por estado, maiores empresas e o que chama atenção |
| **Contratos** | busca, ordenação, planilha CSV e o trecho do diário com CNPJ e valor marcados |
| **Empresas** | ficha da Receita, sinais de atenção e contratos |
| **Atos publicados** | resumo, texto original com os dados marcados e a prova de cada um |
| **Leis e decretos** | quem altera, revoga, prorroga ou cita qual norma |
| **Gráficos** | barras alimentadas por consultas SQL |
| **Buscar diários** | marcar municípios, baixar publicações e ver o histórico |
| **Ajuda** | como usar, glossário e como o programa leu cada diário (linhas e títulos descartados) |

O filtro fica no endereço da página, então voltar, recarregar e guardar o link funcionam. O painel
só atende este computador (`localhost`), recusa pedidos vindos de outros sites e escapa todo texto
antes de pôr na página.

### Status de uma fonte

| status | significa |
|---|---|
| `COM_DADO` | baixou diário com texto, ou já tinha na pasta |
| `SEM_EDICAO` | a API respondeu, mas não houve edição no período |
| `SO_PDF` | houve edição, mas só em PDF escaneado — sem texto |
| `FALHOU` | a rede ou a API não respondeu (o motivo aparece ao passar o mouse) |
| `NUNCA_TENTADA` | ainda não foi coletada |

O estado das fontes (ligada/desligada, último status) fica em
`dados/estado/fontes.txt`, e o histórico em `dados/estado/rodadas.txt` — os dois são
texto, dá para abrir e conferir.

---

## A coleta

Fonte: **[Querido Diário](https://queridodiario.ok.org.br)** (API em `api.queridodiario.org.br`, endereço novo desde set/2026), projeto aberto da
Open Knowledge Brasil que agrega diários oficiais de milhares de municípios, com
API pública e gratuita.

A lista começa com as **27 capitais**, com 5 ligadas (Belo Horizonte, Recife,
Fortaleza, Curitiba, Aracaju). Nem todo município tem diário com texto no
Querido Diário — por isso existe o botão **Descobrir municípios com publicação
recente**: em vez de adivinhar quais fontes têm conteúdo, o programa pergunta à
API quem publicou texto nos últimos dias e acrescenta esses municípios à lista
(desligados; você liga os que quiser).

Cuidados que estão no código:

- **1 segundo entre requisições** — o servidor é público e gratuito;
- **User-Agent identificando o trabalho**, em vez de fingir ser navegador;
- **diário que já está na pasta não é baixado de novo**;
- **falha de uma fonte não derruba a rodada**: ela fica marcada `FALHOU` com o
  motivo, e as outras continuam;
- **uma coleta por vez**: clicar de novo durante uma coleta mostra um aviso.

---

## A janela desktop, o banco e o CSV

O botão **Abrir no navegador** sobe o servidor HTTP com a **mesma** `Aplicacao` e o mesmo banco: as
duas interfaces mostram os mesmos números, porque a leitura e a análise não foram duplicadas. Só os
gráficos usam consultas SQL; as outras telas leem a memória.

**Banco (`persistencia/Banco.java`).** Depois de cada processamento o resultado é gravado
em `dados/saida/diarios.db` (SQLite) numa transação: `atos`, `contratos` e `relacoes`.
Os gráficos usam `GROUP BY`/`SUM`/`COUNT` em vez de laços. O arquivo de texto continua
sendo a fonte da verdade; o banco é uma cópia para consulta e pode ser apagado.

**Empresas (`empresas/`).** `Cnpj` confere os dois dígitos verificadores (sem rede). `ClienteBrasilApi`
consulta `brasilapi.com.br/api/cnpj/v1/{cnpj}` (dado público da Receita) com `User-Agent`, 1 s entre
consultas e tratamento de 404/429/5xx. `ServicoEmpresas` usa o **cache do banco** antes de ir à rede:
a segunda consulta da mesma empresa não usa internet, e reprocessar os diários não apaga o cache.
A consulta só acontece quando o usuário clica; se a API falhar, a janela mostra o motivo e segue funcionando.

**Sinais de atenção (`analise/SinaisDaEmpresa`).** Regras, sem IA: CNPJ com dígito verificador inválido,
situação cadastral que não é ativa, empresa aberta há menos de 12 meses, valor contratado 10 vezes
acima do capital social, e três ou mais contratos. Cada sinal diz **o que isso não prova**: é um lugar
onde vale olhar, nunca uma acusação.

> Caso real: no diário de Belo Horizonte de 25/03/2026 uma resolução do CMAS corrige ("onde se lê /
> leia-se") o CNPJ de uma associação: de `10.987.990/0001-66` para `10.897.990/0001-66`. Só o segundo
> passa na conferência de dígitos. Ela não é contratada, então não aparece na aba Empresas.

### Quanto o programa acerta

Medido por `TestesQualidade` contra `src/test/resources/gabarito.csv` (os 30 atos com CNPJ dos
diários que vêm junto):

| medida | resultado |
|---|---|
| precisão (contratação apontada que existe) | 24 de 24 |
| revocação (contratação existente que foi achada) | 24 de 24 |
| valor certo, entre as achadas | 24 de 24 |

Leia com cuidado: as regras foram corrigidas olhando **estes mesmos diários**, então os números não
valem como previsão para diários novos. O gabarito foi anotado pelo Claude e **precisa ser conferido
pelo grupo**.

O 100% mostra o limite da medida, não que o programa não erra: um diário com outro formato de
tabela ou de extrato ainda não foi medido.

Como o valor é escolhido (`EscolhaDoValor`), e cada contrato diz qual regra usou:

1. coluna "homologado", em tabelas de fornecedores sem `R$`;
2. soma dos lotes, quando a empresa venceu vários;
3. o valor mais próximo do CNPJ na mesma publicação, ignorando preço unitário e o trecho "onde se
   lê"; numa tabela de itens, vale o total rotulado.

A mesma compra publicada em ata e homologação conta uma vez.

**CSV (`persistencia/ExportadorCsv.java`).** Separador `;` e UTF-8 com BOM, que é o que
o Excel em português espera. Campos com `;` ou aspas são protegidos.

---

## Duas peças que não foram dadas em aula

O professor ensinou até a Aula 05. Duas peças do JDK foram usadas além disso,
porque sem elas o programa não teria como buscar o dado real nem mostrar o
painel:

| peça | para quê | por que ela |
|---|---|---|
| `java.net.http.HttpClient` | baixar os diários da API | vem no JDK; nenhuma biblioteca externa |
| `com.sun.net.httpserver.HttpServer` | servir o painel em `localhost` | vem no JDK; evita Spring, Tomcat, Maven |

O resto — ler o JSON da API, ler os formulários do painel, montar o HTML — é
feito à mão com `indexOf`, `substring`, `split` e `StringBuilder`, que são as
Aulas 03 e 04. O painel **não tem JavaScript**: cada botão é um formulário HTML
comum; o Java recebe o clique, faz a ação e devolve a página de novo.

A coleta roda numa `Thread` separada só para a página não ficar travada
enquanto baixa.

---

## Arquitetura: um cérebro, duas portas

```
                 ┌──────────────────────────┐
  janela    ───▶ │ desktop/Janela (JavaFX)  │──┐
                 └──────────────────────────┘  │
                 ┌──────────────────────────┐  │
  navegador ───▶ │ servidor/Servidor        │──┤
                 └──────────────────────────┘  ▼
                 ┌──────────────────────────┐
  terminal  ───▶ │ Principal (menu)         │─▶ Aplicacao ─▶ coleta · etapas · analise
                 └──────────────────────────┘
```

`Aplicacao` concentra todo o trabalho (coletar, ler, interpretar). O menu de
console, a janela e o painel só chamam os métodos dela — por isso os números são
sempre os mesmos nos três.

---

## O pipeline

```
   [0] Coleta            API do Querido Diário → diarios/<municipio>_<data>.txt
   [1] Ingestão          lista a pasta, lê, guarda o bruto
   [2] Limpeza           remove lixo da conversão de PDF
        │                RECUSA o diário sem texto aproveitável
   [3] Fragmentação      corta o diário em atos individuais
        │                só corta com evidência positiva de corpo
   [4] Extração          datas, valores, CNPJ, processos, normas
        │                cada fato guarda a POSIÇÃO no texto
   [5] Portão            ACEITO · DUVIDOSO · REJEITADO, com motivo
   [6] Análise           contratos · grafo · interpretação · leitura de cada ato
```

---

## Sobre os dados pessoais

Diários oficiais publicam **CPF completo** de servidores nomeados, exonerados,
licenciados. O painel mostra esses CPFs mascarados (`***.***.***-20`). A máscara
troca caractere por caractere, então o texto mantém o mesmo tamanho e as
posições dos fatos continuam apontando para o lugar certo.

---

## O que o programa produz

Sobre os dois diários do corpus que vem junto:

```
aracaju_2026-03-11.txt          RECUSADO
   motivo: PDF sem texto extraível (provavelmente escaneado)
   evidência: 1 linha de corpo em 1.715 linhas

belo-horizonte_2026-03-25.txt   PROCESSADO
   limpeza      : 16.338 linhas → 5.478 removidas como lixo
   fragmentação : 221 títulos candidatos → 130 descartados → 91 atos
   portão       : ACEITO 67 · DUVIDOSO 24 · REJEITADO 0
   contratações : 19, somando R$ 2.964.127,60
   grafo        : 4 alterações reais sobre 4 portarias
```

Exemplos de leitura de ato, gerados por regra:

```
Contrata AÇÕES PARA A CIDADANIA (13.630.795/0001-63) por R$ 700.000,00.
  Processo 31.00204095/2026-45.
Ato de pessoal: designação. Também altera Portaria nº 074. Vale desde a publicação (25/03/2026).
Ato de pessoal: exoneração. Atenção: confira no texto, pois há poucos dados encontrados (1).
Notificação, intimação ou multa envolvendo 17 CNPJ(s); não conta como contratação.
```

---

## As decisões de projeto

Esta seção é a documentação do **porquê**. O código não tem comentários: as
razões estão aqui, onde dá para ler de uma vez.

### 1. O texto bruto nunca é alterado

`Diario` guarda `textoBruto` e `textoLimpo` lado a lado. Se a limpeza ou a
fragmentação tiverem defeito, conserta-se o código e roda de novo. Alterar o
original é a única perda que nenhum conserto futuro alcança.

### 2. Recusar é melhor que fingir que leu

O diário de Aracaju tem **269 páginas** e o texto extraído tem **1 linha de
corpo** — é um PDF escaneado, o conteúdo está em imagem.

Sem a recusa explícita, o programa devolveria "0 atos", que é indistinguível de
"dia sem publicação". São coisas diferentes, e `DiarioIlegivelException` carrega
o motivo **e a evidência numérica** que sustenta a recusa.

### 3. Descartar, nunca remontar

A marca d'água vertical do PDF ("Documento assinado digitalmente") sai picotada,
uma ou duas letras por linha, no meio do texto — **5.478 das 16.338 linhas** do
diário de BH.

A tentação é colar os fragmentos de volta em palavras. Foi testado e **piora**:
colar junta o título do ato no parágrafo anterior, e o programa passa a perder
atos que antes achava. Descartar linha curta é seguro — o corpo do documento
está intacto por baixo.

### 4. Só fragmenta com evidência positiva

O diário de Aracaju tem isto:

```
DECRETO NUMERADOS - 8512
    DECRETO SIMPLES - 2026-02-23
    DECRETO SIMPLES - 2026-02-24
    ...
```

Parece lista de atos. É o **sumário**. Um fragmentador que corta sempre que vê
um título cria 30 atos vazios ali, e a partir daí toda contagem do programa
mente.

A regra: título só vira ato se houver corpo de texto depois dele. No diário de
BH isso descarta **130 dos 221** títulos candidatos.

Perder um ato é ruim; inventar 30 é pior, porque o erro não aparece — vira
número no relatório.

### 5. Todo fato guarda a posição no texto

Não é "achei a data 24/03/2026". É "achei `24/03/2026` entre os caracteres
4.502 e 4.512". O método `Fato.provar()` recorta o trecho original em volta, e
a opção 9 do menu mostra isso ato por ato.

Um extrator sem posição pede para acreditar nele. Um extrator com posição
mostra a prova.

### 6. Três saídas no portão, nunca duas

| erro | acontece o quê |
|---|---|
| deixa passar lixo | **aparece** — alguém lê a saída e vê |
| descarta coisa boa | **não aparece nunca** |

Com duas saídas, o caso duvidoso é empurrado para um dos lados e some. Com a
terceira, ele fica contável — os 30 DUVIDOSO do BH são a lista do que o
programa ainda não trata.

`ACEITO` exige sinal positivo. Nenhum caminho leva a "aceita porque não achei
nada errado".

### 7. Procurar a palavra não é classificar

No diário de BH a palavra "altera" aparece **145 vezes** e "prorrog" **125**.
Quase nenhuma fala de norma:

```
"Não haverá alteração dos preços ora registrados"        → contrato
"As demais condições permanecem inalteradas"             → contrato
"prorrogação da vigência da Ata de Registro de Preços"   → contrato
"revoga as contratações dos candidatos"                  → pessoal
```

Um classificador que só procura a palavra criaria **270 relações falsas** num
diário que tem **5 verdadeiras**. Por isso `GrafoNormas.classificar()` começa
eliminando: citação de fundamento legal ("nos termos do Decreto X") e forma
não-dispositiva viram apenas `CITA`.

A ordem das regras também importa. Em `O Art. 2º da Portaria SMC nº 073/2025
passa a vigorar`, o trecho começa com "Art.", que é marca de fundamento — mas o
"passa a vigorar" logo depois é evidência mais forte. Na ordem inversa, a única
alteração real do diário virava menção.

### 8. Sigla de órgão no meio da citação

`Portaria SMC nº 073/2025` não era encontrada porque o extrator não passava
pela sigla do órgão — e essa era a **única** alteração de norma do diário
inteiro. `ExtratorReferencia` aceita a sigla, mas só em MAIÚSCULA no texto
original: aceitar minúscula faria "lei que trata do artigo 5" virar citação a
uma lei número 5.

### 9. Agrupar por CNPJ, não por nome

A mesma empresa aparece escrita de várias formas no diário. O CNPJ é o único
campo estável, então o ranking soma por ele.

---

### 10. Identidade única dentro do diário

Várias portarias de BH começam com a mesma frase ("Lei Federal nº 13.019/2014 e
ao Decreto Municipal nº 16.746/2017...") e a fragmentação tirava o número
dessa linha. Resultado: dois atos diferentes com a mesma identidade
`lei:13019`, e a leitura de um herdava a alteração do outro — o painel dizia
"altera portaria:073" num ato que, no texto logo abaixo, alterava a **074**.

Achado olhando a página do ato, não num teste. Agora, dentro do mesmo diário,
uma identidade repetida ganha `#2`, `#3`, e há um teste que trava isso. Aquela linha também deixou
de virar título: uma linha que termina em vírgula, ou vem depois de uma frase cortada numa
preposição, é continuação de texto.

### 11. A janela depois da citação

Em `Portaria SMC Nº 074/2025, publicada no DOM em 25 de novembro de 2025,
passa a vigorar`, o verbo fica a ~60 caracteres da citação. Com a janela de
60 a alteração se perdia; com 90 ela aparece, e as alterações encontradas
foram conferidas uma a uma no texto (a busca do painel faz isso em segundos).

---

## Onde está cada conteúdo de aula

| pacote | o que faz | conteúdo |
|---|---|---|
| `modelo/` | Diario, Ato, Fato, Contrato, Relacao, Achado | classes, encapsulamento, `equals()` |
| `extratores/` | família de extratores | **herança e polimorfismo** |
| `etapas/` | as etapas do pipeline | `String`, `ArrayList`, arquivos |
| `analise/` | contratos, grafo, interpretação, leitura do ato | agregação, ordenação, percurso em grafo |
| `coleta/` | API, JSON, fontes, rodadas | `String`, `ArrayList`, arquivos, exceções |
| `desktop/` | a janela JavaFX | interfaces, polimorfismo, threads (`Task`) |
| `servidor/` | o painel no navegador | interface `Pagina`, `String`, `StringBuilder` (+ `HttpServer`) |
| `erros/` | duas exceções próprias | **exceção personalizada** |
| `Principal.java` | menu de console | `Scanner`, `switch` |

---

## Estrutura

```
projeto-diarios/
├── pom.xml                     configuracao do Maven (Java 17, sem dependencias)
├── README.md
├── rodar.bat · testar.bat      rodar pelo cmd do Windows
├── dados/
│   ├── diarios/                entrada: um .txt por diario
│   ├── estado/                 fontes ligadas e historico de rodadas (gerado)
│   └── saida/                  relatorios gravados pelo menu (gerado)
└── src/
    ├── main/java/diarios/
    │   ├── Aplicacao.java      o "cerebro": coletar, ler, interpretar
    │   ├── Principal.java      menu de terminal
    │   ├── desktop/            janela JavaFX: Janela, uma classe Aba por tela
    │   ├── servidor/           painel no navegador: Servidor, Moldura, uma classe Pagina por tela
    │   ├── coleta/             API, JSON, fontes, rodadas
    │   ├── etapas/             ingestao, limpeza, fragmentacao, extracao, portao
    │   ├── extratores/         data, valor, CNPJ, processo, norma (heranca)
    │   ├── analise/            contratos, grafo, interpretacao, leitura do ato
    │   ├── modelo/             Diario, Ato, Fato, Contrato, Relacao, Achado
    │   └── erros/              excecoes proprias
    └── test/java/diarios/
        └── Testes.java         testes JUnit 5 sobre dados reais
```
