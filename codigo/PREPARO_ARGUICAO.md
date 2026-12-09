# Preparo para a arguição do código

O professor vai **abrir o código e perguntar**. Este material é pra treinar
isso. Não decore: entenda, e ensaie dizendo em voz alta.

---

## 1. Três regras que valem mais que saber tudo

1. **Nunca invente.** Dizer *"essa parte foi além do que o senhor deu, eu
   entendo o que ela faz, mas não domino o detalhe"* é muito melhor que
   inventar e ser pego. Isso vale principalmente para a Seção 4.
2. **Responda em duas frases:** *o que faz* + *por que foi feito assim*.
   Exemplo: *"`temCorpo` só deixa um título virar ato se tiver texto depois
   dele. Sem isso o sumário do diário virava 30 atos vazios."*
3. **Aponte o arquivo e a linha** enquanto fala. Quem mostra o código
   transmite que conhece o código.

---

## 2. Quem defende o quê (sugestão para 4 pessoas)

| pessoa | pacote | o que dominar |
|---|---|---|
| 1 | `modelo/` + `extratores/` | `Fato`, `Ato`, `Extrator` e as filhas (herança) |
| 2 | `etapas/` | `Limpeza`, `Fragmentacao`, `Portao`, `Ingestao`, `Extracao` |
| 3 | `analise/` | `PainelContratos`, `EscolhaDoValor`, `GrafoNormas`, `Interpretacao`, `Visao` |
| 4 | `Aplicacao` + `coleta/` + `empresas/` + `servidor/` | o fluxo e a parte "fora da aula" |
| 5 (ou dividir a 4) | `desktop/` + `persistencia/` | a janela JavaFX, o banco SQLite e o CSV (Seção 3-B) |

**Todos** precisam saber explicar `Aplicacao.processarPasta()`.

---

## 3. Perguntas por classe

### `Fato.java`
- **O que é um Fato?** Um dado achado no texto (CNPJ, data, valor) junto com a
  posição exata onde foi achado (`inicio` e `fim`). O tipo é um `enum` (`TipoFato`).
- **Por que guardar a posição?** Para provar de onde saiu. O método `provar()`
  recorta o trecho original em volta. Sem posição, o programa pediria pra
  acreditar nele.
- **Por que `equals` e `hashCode`?** Dois fatos são iguais se tiverem o mesmo
  tipo e valor, ignorando a posição. Comparar conteúdo, não referência (Aula 04).
- **Por que os atributos são `private final`?** Encapsulamento: ninguém altera
  um fato depois de criado.

### `Ato.java`
- **O que é um Ato?** Um decreto, portaria ou extrato: a unidade de trabalho.
- **Como nasce a identidade?** `getIdentidade()` monta
  `municipio:especie:numero:data` a partir do conteúdo.
- **Por que não um contador (1, 2, 3)?** Com contador, rodar de novo geraria
  identificadores diferentes.
- **E se dois atos tiverem a mesma identidade?** `desambiguar()` acrescenta
  `#2`, `#3`. Foi um bug real: duas portarias começavam com a mesma linha.

### `Extrator` e as filhas (herança e polimorfismo)
- **Onde está a herança?** `ExtratorCnpj extends Extrator`.
- **Por que `Extrator` é abstrata?** Não faz sentido criar um "extrator
  genérico". Ela define o contrato (`extrair`) e reaproveita `criar` e
  `casaMolde`.
- **Onde está o polimorfismo?** Em `Extracao`: uma lista de `Extrator` com
  cinco classes diferentes, e o laço chama `e.extrair()` sem saber qual é qual.
- **O que é o `@Override`?** Indica que o método sobrescreve o da classe mãe;
  o compilador avisa se a assinatura estiver errada.
- **Como o `casaMolde` funciona?** `9` = qualquer dígito; o resto tem que ser
  idêntico. Anda caractere por caractere com `charAt`.

### `Limpeza.java`
- **O que faz?** Descarta linha com até 3 caracteres (lixo da marca d'água do
  PDF) e recusa o diário que não tem texto suficiente.
- **Por que descartar e não remontar as letras?** Foi testado: remontar colava
  o título de um ato no parágrafo anterior e o programa perdia atos.
- **Por que lançar exceção?** "Diário ilegível" é um resultado possível, não
  um bug. `DiarioIlegivelException` (exceção própria, Aula 05) carrega o
  motivo.
- **Por que 10 linhas longas como mínimo?** O diário de Aracaju (PDF
  escaneado) tem 1. O de BH tem mais de 1.000. O limite separa os dois casos.

### `Fragmentacao.java`
- **O que faz?** Corta o diário em atos.
- **Qual o problema principal?** O sumário parece uma lista de atos.
- **Como resolve?** `temCorpo`: o título só vira ato se houver texto de verdade
  depois. **Na dúvida, não corta.**
- **E uma linha que começa com "Decreto" no meio de uma frase?** `ehContinuacaoDeFrase`:
  se termina em vírgula, ou a linha anterior parou numa preposição, não é título.
- **Por que `LEI COMPLEMENTAR` vem antes de `LEI` na lista?** Porque a busca
  para no primeiro que casa; se `LEI` viesse antes, `LEI COMPLEMENTAR` seria
  lida como `LEI`.

### `Portao.java`
- **Por que três saídas e não duas?** Com duas, o caso duvidoso é empurrado pra
  um lado e some. Com três, fica contável.
- **Como um ato chega em ACEITO?** Passando por todos os `if`. Nenhum caminho
  leva a aceito por omissão.
- **E o motivo?** Toda decisão grava o motivo, inclusive as rejeitadas.

### `Ingestao.java` e a gravação de arquivos (Aula 05)
- **Onde usa arquivo?** `Ingestao` lê (`Files.readString`, `DirectoryStream`); `Coletor` grava o
  diário baixado e `Aplicacao.registrarRodada` acrescenta uma linha ao histórico (`Files.writeString`).
- **Por que `try-with-resources`?** Fecha o arquivo sozinho, mesmo se der erro.
- **E se a pasta não existir?** `Ingestao` captura `IOException`, anota a falha
  e devolve lista vazia; o programa não cai.

### `PainelContratos.java`
- **Como calcula o ranking?** Para cada contratação, procura o fornecedor com aquele CNPJ
  numa lista (`buscar`) e soma (`BigDecimal.add`); depois ordena com `sort`, do maior total para o menor.
- **Quanto custa?** A procura é um laço dentro de outro, O(n²) no pior caso; a ordenação é
  O(n log n). Com dezenas de fornecedores é instantâneo; com milhares, um `HashMap` por CNPJ
  resolveria a procura.
- **Como lê o nome de um MEI?** Ele vem como os oito primeiros números do CNPJ seguidos do nome da
  pessoa. `nomeDeMei` só aceita se esses números forem os do próprio CNPJ. Esse erro apareceu num
  diário que o programa nunca tinha visto; há teste com nomes inventados (`testarNomeDeMei`).
- **Por que agrupar por CNPJ e não por nome?** O nome vem escrito de várias
  formas; o CNPJ não.
- **O que são os papéis (NOTIFICANTE, CONTRATADA)?** Descobrem se o CNPJ é
  fornecedor ou é o órgão que está multando. Nasceu de um erro real.

### `GrafoNormas.java`
- **O que é o grafo?** Uma lista de arestas: *este ato ALTERA/REVOGA/PRORROGA/
  CITA aquela norma*.
- **Por que não procurar só a palavra "altera"?** Ela aparece 145 vezes no
  diário de BH e quase todas são cláusula de contrato.
- **Qual a ordem das regras?** (1) verbo depois da citação, (2) fundamento
  legal, (3) verbo antes. Na dúvida, a relação mais fraca (`CITA`).
- **Como evita relação repetida?** Um `HashSet` guarda as já vistas, usando o
  `equals` e o `hashCode` de `Relacao`.

### `Coletor.java`
- **Como baixa?** `HttpClient` faz um GET na API do Querido Diário, com 1,5 s entre
  pedidos; `Json.java` lê a resposta usando a biblioteca Jackson.
- **E se a API falhar?** Tenta de novo com espera crescente (5s, 15s, 45s) e,
  depois de 3 fontes seguidas com falha, a rodada para.
- **Em que ordem os municípios são buscados?** Numa fila (`Queue` com `ArrayDeque`), em
  `Aplicacao.coletar`: quem entrou primeiro sai primeiro (`poll`). O que sobrar na fila quando a
  rodada para é o que fica para a próxima.
- **Por que existe `Json.java`, se há o Jackson?** Para o resto do `Coletor` pedir só
  "a lista" e "o campo"; trocar de biblioteca mexeria numa classe só.

---

## 3-B. Parte nova: janela JavaFX, banco SQLite e CSV

### `Aba` (interface) e as oito telas
- **O que é `Aba`?** Uma interface: `getTitulo()`, `getDescricao()`, `getConteudo()`, `atualizar()` e
  `focarBusca()`, este com um corpo padrão (`default`) para as telas sem busca.
  Cada tela (`InicioController`, `ContratosController`, `AtosController`...) a implementa.
- **Onde está o MVC?** Nas oito telas. Exemplo, Contratos: o **Model** é `modelo/Contrato`, a **View** é
  `resources/diarios/fxml/contratos.fxml` e o **Controller** é `desktop/controller/ContratosController`.
- **Tudo está no FXML?** O que é fixo, sim. O que depende dos dados (barras, cartões de aviso, links,
  linhas do glossário) o Controller cria.
- **E o menu e os filtros?** Também: `janela.fxml` (menu, cabeçalho e a área das telas) com
  `JanelaController`, e `filtros.fxml` com `FiltrosController`. A janela traz os filtros com
  `<fx:include fx:id="filtros">`, e o controller deles chega no campo `filtrosController`.
- **O que sobrou em `Janela.java`?** Só abrir: banco, tema, carregar `janela.fxml` e mostrar.
- **O que faz o `FXMLLoader`?** Lê o `.fxml`, cria os componentes, cria o Controller indicado em
  `fx:controller`, preenche os campos `@FXML` que têm o mesmo nome do `fx:id` e chama `initialize()`.
  Veja `JanelaController.carregar`.
- **Para que serve o `iniciar(...)` do Controller?** O `FXMLLoader` cria o Controller sem argumentos;
  os dados e a navegação são entregues depois, com `getController()`.
- **Onde há binding?** O total de Contratos acompanha a lista filtrada; o botão "Abrir a publicação"
  desliga sozinho sem linha escolhida; e o que está escondido não ocupa espaço (`managed` ligado a
  `visible`).
- **O que acontece se um `fx:id` for renomeado só de um lado?** O campo fica `null` e a tela quebra ao
  abrir. Um teste (`fxmlCombinaComOController`) compara os dois sem precisar abrir a janela.
- **O que é `Navegador`?** Outra interface, implementada pelo `JanelaController`. A tela pede "abra este
  contrato" sem conhecer as outras telas.
- **Para que servem `Rotulos` e `Prova`?** `Rotulos` traduz o valor interno ("DUVIDOSO",
  "2026-03-25") para o que se lê; as comparações continuam com o valor interno. `Prova` recorta o
  trecho do diário e diz onde destacar o CNPJ e o valor, com CPF mascarado.
- **Como o programa escolhe o valor de um contrato?** `EscolhaDoValor`: o mais perto do CNPJ, desde
  que seja da mesma publicação, não seja preço unitário e não esteja no trecho "onde se lê".
- **Como funciona o filtro de estado e período?** `Visao` pega os diários já processados que passam
  no filtro e recalcula painel, grafo, cobertura e interpretação só com eles. Nada é relido. Nos
  gráficos o mesmo filtro vira `WHERE` no SQL, com um `?` por município.
- **O que deixou o programa mais rápido?** `Ingestao` guarda num `HashMap` os diários já
  processados (chave: nome, tamanho e data do arquivo); `HashSet` no grafo no lugar de procurar na
  lista; `Assunto` calculado uma vez por ato; texto bruto relido do disco só se alguém pedir.
- **Por que o banco é gravado depois?** A tela não precisa esperar o disco; só os gráficos usam SQL.
- **Que cuidados de usabilidade a janela tem?** Linguagem comum, busca em cada lista, tela vazia que
  explica o que fazer, cor sempre com palavra, atalhos de teclado e a prova ao lado do número.
- **Onde está o polimorfismo?** `JanelaController` guarda uma `List<Aba>` e, quando os
  dados mudam, chama `atualizar()` em cada uma sem saber qual é qual.
- **Por que não duplicar a lógica?** As abas só *mostram*; quem lê e analisa é a
  mesma `Aplicacao` usada pelo painel no navegador.

### Painel no navegador (`servidor/`)
- **Onde está o polimorfismo?** `Servidor` guarda uma `List<Pagina>`; para cada pedido acha a
  página pelo `caminho()` e chama `montar()`. É o mesmo desenho das `Aba` da janela.
- **Onde fica o filtro?** No endereço (`?uf=PE&tipo=mes`). `Pedido` lê, monta a `Visao` e repõe os
  parâmetros em cada link.
- **Por que escapar o texto?** `Html.esc` troca `<` e `>`: sem isso, um texto digitado na busca
  viraria código na página (XSS).
- **Outro site consegue mandar o programa coletar?** Não: o servidor só atende `localhost`, confere o
  cabeçalho `Host` e recusa `POST` com `Origin` diferente. Há teste para isso (`TestesPainel`).
- **Por que responder com 303 depois de um `POST`?** Para recarregar a página não repetir a ação.

### `JanelaController.java`
- **Como a tela não trava durante o processamento?** `executar()` roda o trabalho
  numa `Task` (outra thread) e só no `setOnSucceeded` mexe nas abas, de volta na
  thread da interface. Mexer em tela fora dessa thread dá erro.
- **Como a tela Buscar diários sabe que a busca acabou?** Enquanto há busca, um `Timeline`
  pergunta a cada 500 ms se `app.isOcupado()`. Quando fica livre, avisa o `JanelaController` e para.
- **Como a janela se ajusta a uma tela pequena?** `TamanhoDaJanela` calcula pela área útil
  da tela; se não couber 1280×800, abre maximizada e com menos folgas.
- **Por que existe a classe `Abrir`, separada?** O Java recusa iniciar direto uma
  classe que estende `Application` se o JavaFX não estiver no module-path. `Abrir`
  não estende nada e chama `Application.launch`.

### `Banco.java` (SQLite via JDBC)
- **Por que `PreparedStatement` e não concatenar texto?** Para o valor nunca ser
  interpretado como SQL (injeção de SQL) e porque permite inserir em lote.
- **Por que `salvar` usa transação?** Apaga e reinsere tudo; se algo falhar no meio,
  o `rollback` devolve o banco ao estado anterior em vez de deixá-lo pela metade.
- **O que `GROUP BY` faz aqui?** `SELECT municipio, SUM(valor) ... GROUP BY municipio`
  soma por município dentro do banco. Em Java seria um laço com acumulador.
- **O banco guarda dinheiro como?** Como `REAL`: o SQLite não tem tipo decimal. Por isso essa cópia
  serve só para os gráficos; as contas exatas são feitas em Java, com `BigDecimal`.
- **Como sabe que o banco soma certo?** Há teste que compara a soma do SQL com
  `PainelContratos.total()` e o maior fornecedor do SQL com o de `ranking()`.
- **A busca das telas usa SQL?** Não: é feita em Java, para ignorar acentos. O SQL serve aos
  gráficos e ao cache da Receita.
- **O que é `try (Banco b = ...)`?** *try-with-resources*: fecha a conexão sozinho,
  pelo `AutoCloseable`, mesmo se der erro.

### `Cnpj`, `Empresa`, `ClienteBrasilApi`, `ServicoEmpresas`
- **Como o dígito verificador funciona?** Cada um dos 12 primeiros dígitos é multiplicado por um peso
  (5,4,3,2,9,8,7,6,5,4,3,2); soma-se, tira-se o resto da divisão por 11 e `resto < 2 ? 0 : 11 - resto` é o
  13º dígito. Repete-se com 13 dígitos e pesos `6,5,4,...` para o 14º. Está em `Cnpj.digito`.
- **Por que validar antes de consultar?** Número com dígito errado não existe: não gasta consulta nem
  espera 1 s. E o erro vira um *sinal*: no diário de 25/03/2026 há um CNPJ digitado errado.
- **Por que o cache fica no banco?** Para a segunda consulta da mesma empresa não usar internet, e porque
  `salvar()` só apaga atos, contratos e relações, **não** as empresas.
- **Por que o cliente recebe a URL no construtor?** Para o teste apontar para um servidor local
  (`HttpServer` do JDK) em vez da internet. Ninguém precisa de rede para rodar os testes.
- **O que acontece se a BrasilAPI cair?** `ColetaException` com o motivo; a janela mostra e continua.
- **Por que `Empresa.deJson` é "tolerante"?** Campo que não veio vira vazio. Os nomes dos campos
  foram conferidos com uma resposta real (`docs/amostras/`); o teste usa um JSON escrito à mão.

### `SinaisDaEmpresa`
- **Isso é uma acusação?** Não. Cada sinal traz o que ele **não prova** (empresa nova pode ganhar contrato
  legitimamente; capital baixo é comum em empresa pequena). É uma regra com limite, testada nos limites
  (12 meses, 10 vezes o capital).
- **Por que não usar IA?** Regra é explicável: dá para mostrar a linha que gerou cada sinal.

### `ExportadorCsv.java`
- **Por que `;` e BOM?** O Excel em português separa por `;` e só entende acentos em
  UTF-8 se o arquivo começar com o BOM (`\uFEFF`).
- **E um nome com `;` ou aspas?** O campo vai entre aspas e as aspas internas são
  dobradas (`""`). Há teste para isso.

---

## 4. A zona vermelha: o que está além da aula

O professor já sabe que o scraper é extra. Estes são os outros pontos que ele
pode atacar. **Saiba onde estão e tenha a resposta honesta pronta.**

| o quê | onde | resposta curta e honesta |
|---|---|---|
| `Thread` | `Aplicacao.coletarEmSegundoPlano` | "A coleta demora, então roda numa linha de execução separada pra página não travar." |
| `synchronized` | `Aplicacao` (vários métodos) | "Duas linhas de execução mexem nos mesmos dados; `synchronized` deixa uma de cada vez. Entendo o motivo, não domino o detalhe." |
| `volatile` | `Aplicacao.ocupado` | "Garante que a outra linha enxergue o valor atualizado." |
| `() ->` (lambda) | `new Thread(() -> {...})` | "É um jeito curto de passar um bloco de código. Equivale a uma classe que implementa `Runnable`." |
| `this::atender` | `Servidor.iniciar` | "Referência a um método: diz ao servidor qual método chamar em cada endereço." |
| `HttpServer` | `Servidor` | "Vem no JDK; recebe pedido do navegador e devolve a página." |
| `Pattern` (expressão regular) | `EscolhaDoValor`, `PainelContratos` | "Descreve um formato de texto, como a linha 'Cidade, dia de mês de ano'. Usamos onde `indexOf` ficaria longo demais." |
| `Comparator` | `PaginaContratos.listar` | "Diz como comparar dois itens, para ordenar por valor, nome ou data." |
| `switch` com `->` | `Rotulos` | "Devolve um valor para cada caso; com `enum`, o compilador exige todos os casos." |
| método `default` em interface | `Aba.focarBusca`, `Pagina.usaFiltro` | "Um corpo padrão: só quem precisa de outro comportamento sobrescreve." |
| `Locale.ROOT` | `Html.barra`, `PaginaGraficos` | "No Windows em português o `String.format` usa vírgula, e o CSS exige ponto." |
| Maven (`pom.xml`) | `codigo/` | "Descreve o projeto e baixa as bibliotecas: JavaFX (controles e FXML), AtlantaFX, SQLite JDBC e Jackson, mais o JUnit para os testes." |
| JUnit 5 | `src/test/.../Testes.java` | "Biblioteca padrão de testes em Java. `@Test` marca o método, `assertEquals` compara o esperado com o obtido, e o `mvn test` roda tudo. O GitHub Actions roda isso a cada push." |
| Jackson | `coleta/Json`, `empresas/Empresa` | "Biblioteca que lê JSON. Antes tínhamos um leitor feito à mão (109 linhas); agora são 40, e o Jackson já trata acento escapado, `null` e aninhamento." |
| `HttpClient` + cache | `empresas/` | "Consulta a BrasilAPI; a resposta fica no banco, então a segunda vez não usa rede." |
| `enum` | `modelo/Decisao`, `Acao`, `TipoFato` | "Um conjunto fixo de valores. Trocou os textos soltos como \"ACEITO\": errar a digitação vira erro de compilação." |
| JavaFX | `desktop/` | "Biblioteca de interface gráfica. Não vem no JDK, por isso entrou como dependência no `pom.xml`." |
| JDBC / SQLite | `persistencia/Banco` | "JDBC é a API padrão do Java para banco de dados; o SQLite é um banco que mora num arquivo só." |
| `Task` do JavaFX | `JanelaController.executar` | "A interface só pode ser mexida pela thread dela. O trabalho pesado roda numa `Task` e, quando termina, a tela é atualizada de volta na thread certa." |

**Se ele perguntar "por que usou isso se não foi dado?"** a resposta é:
*"Sem `HttpClient` não haveria como buscar o dado real, e sem `HttpServer` não haveria o painel
no navegador. A janela JavaFX e o banco foram pedidos pelo professor. São quatro bibliotecas:
JavaFX, AtlantaFX para os temas, SQLite JDBC para o banco e Jackson para ler JSON."*

---

## 5. Exercícios: "altere o código aqui na minha frente"

Muito professor pede isso. **Treinem os três até fazer sem olhar.**

### Exercício A — achar um tipo novo de dado (CEP)
1. Em `modelo/TipoFato.java`, acrescente `CEP` à lista do `enum`.
2. Crie `extratores/ExtratorCep.java`:
```java
package diarios.extratores;

import diarios.modelo.Fato;
import diarios.modelo.TipoFato;
import java.util.ArrayList;
import java.util.List;

public class ExtratorCep extends Extrator {
    private static final String MOLDE = "99999-999";

    public ExtratorCep() { super(TipoFato.CEP); }

    @Override
    public List<Fato> extrair(String texto) {
        List<Fato> achados = new ArrayList<>();
        for (int i = 0; i + MOLDE.length() <= texto.length(); i++) {
            if (casaMolde(texto, i, MOLDE)) {
                achados.add(criar(texto.substring(i, i + MOLDE.length()),
                                  i, i + MOLDE.length()));
                i += MOLDE.length() - 1;
            }
        }
        return achados;
    }
}
```
3. Em `etapas/Extracao.java`: o `import diarios.extratores.ExtratorCep;` e, no construtor,
   `extratores.add(new ExtratorCep());`
4. Em `analise/Rotulos.java`, no método `tipoDeFato`: `case CEP -> "CEPs";`

**Sem o passo 4 não compila**, e vale mostrar: o `switch` sobre um `enum` exige todos os casos, então
o compilador aponta o lugar esquecido.

**Testado:** os testes continuam passando. No diário de BH o extrator acha 4 ocorrências (por
exemplo `03333-050`), e uma delas (`98427-436`) é um pedaço de telefone.

**O que isso prova:** herança e polimorfismo; o laço de `Extracao` não mudou. **A limitação:** o
molde pega pedaço de outro número; o passo seguinte seria conferir o que vem antes e depois, como
`ExtratorCnpj` já faz.

### Exercício B — deixar o portão mais rígido
Em `etapas/Portao.java`, mude `FATOS_MINIMOS = 2` para `3`. **Resultado medido:** o diário de BH passa
de **67 aceitos / 24 duvidosos** para **60 aceitos / 31 duvidosos**. Feche o programa, rode de novo
e mostre na tela **Gráficos**, em "Quanto da leitura é confiável": os atos a conferir sobem de 25
para 33. *Por que isso é bom de mostrar:* comprova que o limite é um parâmetro.

### Exercício C — reconhecer outro tipo de ato
Em `etapas/Fragmentacao.java`, acrescente `"CONVENIO"` à lista `ESPECIES`. Atenção à ordem: nomes
mais longos antes dos curtos.

**Resultado medido:** nestes diários nada muda, porque nenhum ato tem título começando por
"Convênio". Avise antes de rodar. Se a palavra acrescentada aparecer nos diários (por exemplo
`"PREGAO"`), os atos são cortados em outros pontos e há **teste que falha de propósito**: o resultado
mudou e precisa ser conferido de novo.

### Exercício D — uma consulta nova no banco
Em `Banco.java`, acrescente `contratosPorPapel(municipios, de, ate)` copiando `atosPorDecisao` e
trocando a seleção por `SELECT papel, COUNT(*) FROM contratos` e o agrupamento por
`GROUP BY papel`. Depois
diga onde ligaria o resultado em `graficos.fxml` (um novo cartão) e em `GraficosController.atualizar()`.
**O que isso prova:** que dá para criar uma consulta nova sem mexer na análise.

---

## 6. Perguntas gerais que costumam aparecer

- **Quando usam `ArrayList` e quando `HashMap`?** `ArrayList` para guardar em ordem e
  percorrer, que é o caso comum. `HashMap` ou `HashSet` onde se procura muito por uma chave:
  diários já lidos, relações já vistas, atos por identidade. Na busca, uma fila (`ArrayDeque`).
- **Por que declarar `List` e criar `ArrayList`?** O resto do código só depende da interface; dá
  para trocar a implementação mexendo numa linha.
- **Por que `BigDecimal` para dinheiro?** `double` é binário e erra centavos. `BigDecimal` é exato;
  soma com `add`, compara com `compareTo` e é criado a partir de texto, não de `double`.
- **Por que o getter devolve uma lista só de leitura?** Para ninguém de fora mudar o objeto sem
  passar pelos métodos dele. Tentar `getAtos().clear()` lança `UnsupportedOperationException`.
- **O que o construtor recusa?** Dado impossível, com `IllegalArgumentException` (`modelo/Exigir`).
  Há testes para as duas coisas em `TestesModelo`.
- **Por que o banco, se o texto já bastava?** O texto continua sendo a fonte
  da verdade (qualquer pessoa abre e confere). O banco guarda uma cópia do
  resultado para consultar com SQL (soma por município, ranking) sem
  reprocessar tudo, e é o que alimenta os gráficos.
- **O que acontece se o diário vier vazio?** `Limpeza` lança
  `DiarioIlegivelException`, o diário é recusado com motivo e o programa segue.
- **Como você sabe que o programa acerta?** 57 testes JUnit 5 sobre diários reais; um deles
  compara as contratações com um gabarito anotado à mão (precisão, revocação e valor 24/24, medidos nos
  mesmos diários usados para corrigir as regras; em diário novo esperamos erros, e o primeiro que
  testamos revelou um). E a página do ato mostra cada
  fato com o trecho original.
- **O que é o "fecho"?** A linha "Belo Horizonte, 23 de março de 2026" encerra uma publicação. O
  `EscolhaDoValor` não pareia um CNPJ com um valor que está do outro lado dessa linha, porque um
  "ato" pode juntar várias publicações quando o título da seguinte não é reconhecido.
- **Quais são as limitações?** Só foi validado com diários de texto; PDF
  escaneado não é lido (precisaria de OCR); alguns nomes de empresa não são
  identificados; contrato sem CNPJ no texto não entra no total; 20% dos atos ficam
  marcados como "Conferir", e isso aparece na tela.
- **Por que um projeto de diários oficiais?** Dado público, real e bagunçado,
  que exige decisões de programação, não só ler arquivo.

---

## 7. Autoteste (10 minutos, em voz alta)

1. Explique o que `Aplicacao.processarPasta()` faz, em ordem.
2. O que é um `Fato` e por que guarda a posição?
3. Mostre herança no projeto e diga onde está o polimorfismo.
4. O que a `Limpeza` faz e quando lança exceção?
5. Por que o `Portao` tem três saídas?
6. Como o `Fragmentacao` evita contar o sumário como atos?
7. Como o `ranking()` soma por CNPJ, quanto isso custa e por que não é problema aqui?
8. Faça o Exercício A sem olhar.
9. Explique o que `synchronized` faz e onde aparece.
10. O que acontece se a API estiver fora do ar?

Para a janela e o banco:

11. Por que a janela usa `Task` e não faz o trabalho direto no clique do botão?
12. Por que `salvar` do banco usa transação?
13. Como o dígito verificador do CNPJ é calculado? Mostre em `Cnpj.digito`.
14. Por que a consulta de CNPJ só acontece ao clicar, e por que existe o cache?
15. Cite um sinal de atenção e diga o que ele **não** prova.

Se você errou mais de 3, releia as Partes 2 e 3 do `GUIA_DE_ESTUDO.md` e
debug o `processarPasta()` no IntelliJ.
