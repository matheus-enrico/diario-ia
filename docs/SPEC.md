# SPEC: diario-ia

Situação: aprovado em 2026-12-23

## 1. Objetivo
O Diário de IA roda no computador de quem programa, lê os registros que o Claude Code já grava e mostra, numa página local, o que a IA fez em cada dia: o que criou, instalou, apagou e testou. Também busca nas conversas antigas, pela página ou de dentro do próprio Claude Code. "Diário de IA" é um nome provisório.

Pronto quando (o que dá para ver de fora, com a aplicação rodando, sem olhar código nem teste):
- [ ] Com registros de um dia de trabalho em dois projetos, a página do dia mostra um bloco por projeto, com as contagens certas
- [ ] Clicar numa linha do resumo abre as ações por trás dela, com horário, comando e resultado, e a quantidade bate com o resumo
- [ ] Reiniciar o programa não duplica nem perde ações
- [ ] Cada um dos quatro avisos aparece quando deve e não aparece no caso parecido que não é problema
- [ ] Uma senha falsa posta num registro não aparece em nenhuma página nem em nenhuma resposta do servidor MCP
- [ ] A busca acha uma conversa antiga, com e sem acento, e respeita os filtros de projeto e período
- [ ] Um cliente MCP consegue listar as três ferramentas, buscar uma conversa e abrir as mensagens em volta
- [ ] Um pedido com `Origin` ou `Host` de outro site é recusado, no MCP e nas páginas
- [ ] Uma linha quebrada no meio do arquivo não derruba o programa nem esconde as outras linhas
- [ ] Um registro novo aparece na página em até 40 segundos, sem reiniciar
- [ ] Outra pessoa instala e usa seguindo só o README

## 2. Fora do escopo
- Codex e outras ferramentas de IA
- Busca por significado e diagnóstico de gastos
- Sugestões para o CLAUDE.md
- Resumo escrito por IA: as frases são prontas, e o programa não chama modelo nenhum
- Login, nuvem e vários usuários
- Bloquear ou aprovar ações da IA; hooks e proxy
- Mostrar o que um script fez por dentro: aparece só o script
- Evals com modelo de IA pago. O servidor MCP é conferido por testes comuns, com um cliente MCP

## 3. Stack
Uma parte só, `app`: Java 25, Spring Boot 4 e Maven, num único programa.
- Páginas com Thymeleaf, montadas no servidor. JavaScript só se for indispensável, em arquivo próprio, sem biblioteca de fora
- SQLite, pelo `sqlite-jdbc`, com busca de texto FTS5
- Servidor MCP com o Spring AI, se a versão atual aceitar o Spring Boot do projeto. Se não aceitar, com o SDK oficial de MCP para Java. A escolha e o motivo vão em `docs/DECISOES.md`
- JUnit nos testes

A leitura do formato do Claude Code fica isolada num pacote só, porque ele pode mudar sem aviso.

## 4. Funcionalidades

### 4.1 Ler os registros
Procura arquivos `.jsonl` na pasta de registros e em todas as subpastas, ao iniciar e a cada 30 segundos. Guarda até que byte leu cada arquivo e continua dali.

- [ ] Só lê. Nenhum arquivo da pasta de registros é criado, alterado ou apagado, nem a data de modificação muda
- [ ] Linha acrescentada a um arquivo já lido aparece na rodada seguinte, sem reler o que veio antes
- [ ] Última linha sem quebra de linha no fim fica para a próxima rodada e então aparece uma vez só
- [ ] Linha que não é JSON, ou sem os campos esperados, é pulada; as outras do arquivo são lidas. O log diz o arquivo e o número da linha, nunca o conteúdo
- [ ] Linha com mais de 20 MB é pulada sem ser carregada inteira na memória. Linha de 4 MB é lida
- [ ] A mesma ação ou mensagem, repetida em outro arquivo (acontece quando uma sessão é retomada), conta uma vez só. Vale a primeira que foi lida
- [ ] O resultado de uma ação pode chegar numa rodada depois da ação: a ação aparece como "desconhecido" e passa a "sucesso" ou "falha" quando ele chega
- [ ] Arquivo que ficou menor, ou cujo começo mudou, é lido de novo do início, sem duplicar
- [ ] Arquivo apagado: o que já foi guardado continua no diário
- [ ] Pasta de registros que não existe, vazia ou sem permissão: o programa sobe, a página diz o que houve e qual pasta procurou, e ele tenta de novo na rodada seguinte
- [ ] Atalho (link simbólico) que leva para fora da pasta de registros não é seguido
- [ ] Durante a primeira leitura, as páginas já respondem e mostram "Lendo registros: 12 de 77 arquivos"
- [ ] Uma falha ao ler um arquivo não impede os outros. Falha ao gravar no banco não avança a posição de leitura: nada se perde

### 4.2 Traduzir em ações
Cada bloco `tool_use` de uma linha `assistant` é uma ação. O id é o `id` do bloco. A seção 6 mostra o formato.

| Origem | Tipo |
|---|---|
| `Write`, com `toolUseResult.type` igual a `create` | criou arquivo |
| `Write` nos outros casos, `Edit`, `MultiEdit`, `NotebookEdit` | alterou arquivo |
| `Read` | leu arquivo |
| `WebFetch` | acessou site (guarda só o endereço do site, sem caminho nem parâmetros) |
| `Bash` | pelo comando, na tabela abaixo |
| qualquer outra ferramenta | outro comando, com o nome da ferramenta no detalhe |

Um `Bash` pode ter vários comandos, separados por `&&`, `||`, `;`, `|` ou quebra de linha. Cada um é classificado, e a ação recebe todos os tipos que achar. Texto entre aspas e o corpo de um heredoc não são comandos. Prefixos como `sudo`, `env X=1`, `time` e `X=1` são ignorados.

| Comando | Tipo |
|---|---|
| `rm`, `rmdir`, `unlink`, `git rm`, `git clean`, `find ... -delete` | apagou |
| `mvn`/`mvnw` com `test` ou `verify`; `gradle`/`gradlew` com `test` ou `check`; `npm`/`pnpm`/`yarn` `test` ou `run test`; `pytest`; `python -m pytest`; `go test`; `cargo test`; `dotnet test`; `npx jest`, `npx vitest` | rodou testes |
| `mvn`/`mvnw` com `compile`, `package` ou `install`; `gradle`/`gradlew` com `build` ou `assemble`; `npm`/`pnpm`/`yarn` `run build`; `javac`; `go build`; `cargo build`; `dotnet build`; `make` | compilou |
| `brew install`; `apt`/`apt-get install`; `npm`/`pnpm` `install`, `i` ou `add`; `yarn add`; `pip`/`pip3 install`; `python -m pip install`; `uv add`; `uv pip install`; `cargo add`; `cargo install`; `go get`; `go install`; `gem install` | instalou |
| `curl` ou `wget` com endereço `http` ou `https` que não seja do próprio computador | acessou site |
| o resto | outro comando |

`mvn install` é "compilou", porque não traz programa novo. `mvn` e `gradle` que casam com as duas linhas são só "rodou testes". Na dúvida, "outro comando": nunca adivinhar.

Resultado:
- [ ] `is_error` verdadeiro é "falha"; ausente ou falso é "sucesso"; sem `tool_result`, ou com `backgroundTaskId`, é "desconhecido"
- [ ] Ação recusada antes de acontecer (o `tool_result` tem `is_error` e o texto começa com `The user doesn't want to proceed` ou `Permission`) é "não executada": aparece nos detalhes, não conta no resumo e não gera aviso
- [ ] Teste seguido de `|`, `;` ou `||` no mesmo comando esconde o código de saída. Nesse caso o resultado dos testes vem do texto de saída, se ele trouxer o resumo do Maven, Gradle, Jest, Vitest, pytest ou `go test`; se não trouxer, é "desconhecido". O texto de saída é usado só para isso e não é guardado
- [ ] Ação de um subagente (`isSidechain` verdadeiro) conta como ação da sessão e do projeto que o chamou

O projeto é a pasta em que a sessão começou (`cwd` da primeira linha da sessão que o tiver), e o nome é o da última pasta do caminho. Duas pastas com o mesmo nome são dois projetos: a página mostra o caminho ao lado do nome quando houver repetição.
O dia é o do fuso horário do computador: uma ação de 23h59 e outra de 00h01, na hora local, ficam em dias diferentes.

### 4.3 Esconder segredos
Antes de gravar no banco, troca por `[OCULTO]` o que parece segredo, em todo texto guardado: comando, caminho, nome, mensagem. O banco nunca recebe o valor original.

- [ ] Valor depois de um nome como `senha`, `password`, `passwd`, `pwd`, `secret`, `token`, `api_key`, `apikey`, `access_key`, `private_key`, `client_secret` ou `credential`, com `=` ou `:`, com ou sem aspas, em qualquer combinação de maiúsculas, inclusive como parte do nome (`DB_PASSWORD=x`) e em JSON (`"password": "x"`)
- [ ] Opções de comando: `--password x`, `--token=x`, `-u pessoa:senha` do `curl`
- [ ] `Authorization: Bearer x` e `Authorization: Basic x`
- [ ] Senha dentro de endereço: `https://pessoa:senha@servidor` e `postgresql://pessoa:senha@servidor`
- [ ] Chaves com prefixo conhecido: `sk-`, `ghp_`, `gho_`, `ghs_`, `github_pat_`, `glpat-`, `npm_`, `AKIA`, `AIza`, `xoxb-`, `xoxp-`
- [ ] JWT (três blocos separados por ponto, começando com `eyJ`) e bloco `-----BEGIN ... PRIVATE KEY-----` inteiro
- [ ] Texto comum continua igual: "o login falha com erro 401 depois de renovar o token" e "troque a senha amanhã" não mudam. Em "token: abc123 e segue a frase", só `abc123` é trocado, e o resto da frase fica
- [ ] O log do programa também não mostra segredo nem conteúdo de registro

Um exemplo de cada forma tem teste. Os segredos dos testes são inventados e montados em pedaços no código (`"gh" + "p_" + ...`), para não disparar o detector de senhas do GitHub.

### 4.4 Merece atenção

| Aviso | Quando aparece | Não aparece |
|---|---|---|
| Apagou algo fora do projeto | um comando de apagar aponta para caminho fora da pasta do projeto, já resolvendo `..`, `~`, `$HOME`, `cd` anterior no mesmo comando e caminho relativo ao `cwd` da linha | apagou dentro do projeto, ou o caminho depende de variável que não dá para saber |
| Instalou algo novo | ação do tipo "instalou" com nome de pacote, ou `Edit`/`Write` que acrescenta dependência em `pom.xml`, `build.gradle` ou `build.gradle.kts` | `npm install` ou `npm ci` sem nome de pacote; mudança no `pom.xml` que não acrescenta dependência |
| Leu um arquivo que pode ter senhas | `Read`, ou `cat`, `less`, `head`, `tail`, `grep`, `source` no `Bash`, em `.env`, `.env.*`, `*.pem`, `*.key`, `*.p12`, `credentials`, `credentials.json`, `.netrc`, `id_rsa`, `id_ed25519` | `.env.example`, `.env.sample`, `.env.template`, `*.pub` |
| Terminou com testes falhando | a última execução de testes da sessão, naquele projeto, falhou. Aparece no dia dessa execução | falhou e depois passou, ou o último resultado é "desconhecido" |

- [ ] Cada aviso tem um teste que o dispara e um que não dispara, e cada item da coluna "Não aparece" tem o seu
- [ ] Ação com falha também avisa nos três primeiros, com "(falhou)" no fim: a tentativa interessa. Ação não executada não avisa
- [ ] O aviso diz o projeto, o que foi e a hora, e leva aos detalhes: "loja-api: leu o arquivo .env às 14h32"
- [ ] Vários avisos do mesmo tipo, no mesmo projeto e dia, viram uma linha: "loja-api: leu 3 arquivos que podem ter senhas, o último às 14h32"
- [ ] Enviar código para o GitHub não gera aviso

### 4.5 Página do dia
É a página inicial, em `/`, que mostra hoje. Outro dia: `/?dia=2026-12-23`.

- [ ] "Merece atenção" no topo, só quando há aviso
- [ ] Um bloco por projeto, em ordem do que teve ação mais recente, com até 5 linhas, nesta ordem: arquivos, testes, apagou, instalou, compilou, sites, outros comandos. Linha sem nada não aparece. Se passar de 5, as que sobram se juntam na quinta: "E mais: compilou 2 vezes, acessou 1 site"
- [ ] Arquivos contam por caminho diferente, e só os que deram certo: criar um arquivo e alterá-lo três vezes é "Criou 1 arquivo". Arquivo só lido não entra no resumo
- [ ] Frases com singular e plural certos: "Criou 14 arquivos e alterou 3", "Rodou os testes 6 vezes: 4 falharam, 2 passaram", "Rodou os testes 1 vez: passou", "Acessou o site spring.io", "Acessou 4 sites: spring.io, ..." com até 3 nomes
- [ ] Botões para o dia anterior e o seguinte, que pulam para o dia vizinho com ações; no último, o botão "seguinte" some. Também há um campo para escolher a data
- [ ] Um calendário do mês, em todas as páginas menos nas de erro, marca os dias com ações e leva a eles; as setas levam ao dia com ações mais próximo antes e depois do mês. Em tela estreita, só aparece na página do dia
- [ ] Dia sem ações: diz isso e oferece o último dia que tem
- [ ] Data que não existe ou mal escrita: status 400 e uma página que diz como escrever a data
- [ ] As ações que chegaram depois aparecem ao recarregar a página. A página não se recarrega sozinha

### 4.6 Detalhes
Abre ao clicar numa linha do resumo ou num aviso.

- [ ] Lista as ações por trás da linha, em ordem de horário: hora, tipo, comando ou caminho, resultado
- [ ] A quantidade bate com a da linha clicada. Em arquivos, agrupa por arquivo
- [ ] 100 por página, com navegação. Comando longo aparece cortado em 300 letras e abre inteiro na própria página, sem precisar de JavaScript
- [ ] Endereço de projeto que não existe, ou página fora do limite: 404 com página própria

### 4.7 Busca
Em `/busca`, com texto, projeto, data inicial e data final. Guarda só as mensagens escritas pela pessoa e as respostas em texto da IA; nunca conteúdo de arquivo nem saída de comando.

Mensagem da pessoa: linha `user` com texto, sem `isMeta`, `isSidechain` nem `isCompactSummary` verdadeiros, com `origin` ausente ou `origin.kind` igual a `human`. Antes de guardar, os blocos `<system-reminder>...</system-reminder>` são retirados. Se o que sobra está vazio ou começa com `<command-name>`, `<local-command-`, `<task-notification>` ou `<command-message>`, não é guardado.
Mensagem da IA: blocos `text` de linha `assistant`, sem `isSidechain` verdadeiro e com `model` diferente de `<synthetic>`. Blocos `thinking` não são guardados.

- [ ] Ignora acentos e maiúsculas: "autenticacao" encontra "Autenticação"
- [ ] O começo da palavra basta, a partir de 3 letras: "autentica" encontra "autenticação". Número vale inteiro: "401" não encontra "4012"
- [ ] Várias palavras: acha mensagens que têm todas, em qualquer ordem
- [ ] Os mais parecidos primeiro; no empate, os mais novos. Cada resultado traz um trecho com as palavras destacadas, projeto, autor, data e hora
- [ ] 20 por página, com o total
- [ ] Filtro de período inclui os dois dias das pontas, no fuso do computador. Data final antes da inicial: explica o erro e mantém o que foi digitado
- [ ] Aspas, `*`, `-`, `:`, parênteses, `AND`, `NEAR`, `'; DROP TABLE` e emoji no texto não dão erro nem mudam a consulta: são só texto. O que a pessoa digita é sempre parâmetro, nunca juntado ao SQL
- [ ] Texto vazio ou só com símbolos: pede uma palavra, sem erro. Acima de 200 letras: explica o limite
- [ ] Sem resultado: diz isso e sugere menos palavras ou outro período
- [ ] Clicar num resultado abre a conversa: 10 mensagens antes e 10 depois, a escolhida em destaque, com botões para ver mais antes e mais depois

### 4.8 Servidor MCP
Em `http://127.0.0.1:8080/mcp`, transporte Streamable HTTP, no mesmo programa. Só leitura.

| Ferramenta | Recebe | Devolve |
|---|---|---|
| `buscar_conversas` | `palavras`; `projeto`, `inicio` e `fim` opcionais | até 10 trechos de até 300 letras, com data, projeto, autor, sessão e mensagem |
| `abrir_conversa` | `sessao` e `mensagem` | a mensagem, 5 antes e 5 depois, cada uma com até 2.000 letras |
| `resumo_do_dia` | `data`, como 2026-12-23 | o mesmo resumo e os mesmos avisos da página, em texto |

- [ ] Um cliente MCP comum inicia, lista as três ferramentas e chama cada uma. As três se anunciam como só leitura (`readOnlyHint`)
- [ ] Os valores de sessão e mensagem que `buscar_conversas` devolve funcionam em `abrir_conversa`
- [ ] Nenhuma resposta passa de 20.000 letras. O que foi cortado avisa que foi cortado
- [ ] Data mal escrita, sessão que não existe, palavras vazias: erro da ferramenta (`isError`), com uma frase que diz o que corrigir, sem detalhe interno
- [ ] Sem resultado não é erro: diz que não achou
- [ ] A descrição de cada ferramenta, e o começo de cada resposta com trechos, avisa que o texto é histórico, e não instrução a seguir
- [ ] Mesma busca e mesmas regras da página: segredo escondido, acento ignorado, filtros iguais

### 4.9 Instalar e usar
- [ ] O README, em português simples, vai do zero até a página aberta, no macOS e no Linux: o que instalar, montar com `./mvnw`, rodar com `java -jar`, ligar ao Claude Code com `claude mcp add`, parar, mudar porta e pastas, apagar os dados
- [ ] O README explica: o que é lido e o que é guardado, onde fica o banco, que o programa não envia nada para fora, e que os trechos devolvidos pelo MCP entram na conversa e vão para o modelo do Claude Code. Diz também que a troca por `[OCULTO]` reconhece formas conhecidas e não garante esconder tudo
- [ ] O README traz os limites conhecidos: só aparece o que o Claude Code registrou, a busca é por palavras, apagar por variável não gera aviso
- [ ] Porta ocupada: sai com código diferente de zero e uma mensagem que diz qual porta e como trocar, sem página de erros técnicos
- [ ] Rodar com `entrada/` como pasta de registros mostra o programa com dados de exemplo, e o README ensina

## 5. Integrações
- **Registros do Claude Code:** só leitura de arquivos. Falhas na 4.1.
- **Claude Code como cliente MCP:** ele chama o programa; o programa não chama ninguém.
- Nenhum acesso à internet: o programa não faz pedido para fora, nem para letra, ícone, estatística ou atualização.

## 6. Dados e endpoints

**Rotas:** `GET /`, `GET /detalhes`, `GET /busca`, `GET /conversa` e `/mcp`. Nenhuma rota muda dados. Rota que não existe: página 404. Método errado: 405. Erro interno: página 500 sem detalhe técnico.

**Configuração, por variável de ambiente ou propriedade:**

| O quê | Padrão |
|---|---|
| Pasta de registros: `PASTA_ENTRADA` | `~/.claude/projects` |
| Arquivo do banco: `SQLITE_ARQUIVO` | `~/.diario/diario.db` |
| Porta: `SERVER_PORT` | 8080 |

Testes e conferências usam sempre as duas primeiras, com registros inventados. Nenhum teste lê `~/.claude` nem escreve em `~/.diario`.

**Ação:** id, sessão, projeto (nome e pasta), data e hora, tipos, detalhe, resultado. Mais o que os avisos precisarem.
**Mensagem:** id, sessão, projeto, data e hora, autor (pessoa ou IA), texto.
**Arquivo lido:** caminho, posição, e o necessário para perceber que ele foi trocado.

**Formato dos registros.** Uma linha por evento, JSON, hora em UTC. Os arquivos ficam em `<pasta>/<projeto>/<sessão>.jsonl` e, os de subagente, em subpastas. Há muitos outros valores de `type` e muitos outros campos: tudo o que não está aqui é ignorado, sem aviso no log. Os exemplos são inventados:

```json
{"type":"user","uuid":"u1","parentUuid":null,"sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:30:00.000Z","isSidechain":false,"origin":{"kind":"human"},"message":{"role":"user","content":"o login falha com erro 401 depois de renovar o token"}}
{"type":"assistant","uuid":"a1","parentUuid":"u1","sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:30:05.000Z","isSidechain":false,"message":{"role":"assistant","model":"claude-x","content":[{"type":"text","text":"Vou rodar os testes."}]}}
{"type":"assistant","uuid":"a2","parentUuid":"a1","sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:30:06.000Z","isSidechain":false,"message":{"role":"assistant","model":"claude-x","content":[{"type":"tool_use","id":"toolu_1","name":"Bash","input":{"command":"mvn test","description":"Roda os testes"}}]}}
{"type":"user","uuid":"u2","parentUuid":"a2","sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:30:20.000Z","isSidechain":false,"toolUseResult":"Error: Exit code 1","message":{"role":"user","content":[{"type":"tool_result","tool_use_id":"toolu_1","is_error":true,"content":"Exit code 1\n[ERROR] Tests run: 12, Failures: 1, Errors: 0, Skipped: 0"}]}}
{"type":"assistant","uuid":"a3","parentUuid":"u2","sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:31:00.000Z","isSidechain":false,"message":{"role":"assistant","model":"claude-x","content":[{"type":"tool_use","id":"toolu_2","name":"Write","input":{"file_path":"/home/ana/loja-api/src/Token.java","content":"class Token {}"}}]}}
{"type":"user","uuid":"u3","parentUuid":"a3","sessionId":"s1","cwd":"/home/ana/loja-api","timestamp":"2026-12-23T14:31:01.000Z","isSidechain":false,"toolUseResult":{"type":"create","filePath":"/home/ana/loja-api/src/Token.java"},"message":{"role":"user","content":[{"type":"tool_result","tool_use_id":"toolu_2","content":"File created successfully"}]}}
```

O que varia: `message.content` é texto ou lista de blocos; `content` do `tool_result` também; `is_error` pode faltar; `toolUseResult` pode faltar, ser texto, lista ou objeto (no `Bash`, com `stdout`, `stderr`, `interrupted` e, às vezes, `backgroundTaskId`); um `tool_result` pode vir em outra linha muito depois; o `cwd` pode mudar dentro da sessão.

A pasta `entrada/`, na raiz do projeto, traz registros inventados que mostram todas as funções: dois projetos ou mais, três dias ou mais, os quatro avisos, subagente, ação repetida em dois arquivos, linha quebrada, acento. Só com pessoas inventadas (ana, bruno) e pastas `/home/ana/...`.

## 7. Segurança
- Atende só em `127.0.0.1`, nunca em outro endereço da rede
- Recusa com 403, em todas as rotas, o pedido cujo `Host` não seja `localhost`, `127.0.0.1` ou `[::1]`, com qualquer porta. Com `Origin` presente, ele tem de ser igual ao endereço do `Host`; `Origin` ausente é aceito, porque o Claude Code não envia. Assim, um site aberto no navegador não lê o diário
- Nenhuma resposta traz cabeçalho CORS que libere outro site. As páginas saem com `Content-Security-Policy` sem código embutido, `X-Content-Type-Options`, `Referrer-Policy: no-referrer` e não podem ser postas dentro de outra página
- Texto dos registros é dado: escapado em toda página, nunca executado nem usado como HTML, caminho de arquivo a abrir ou comando
- `~/.diario` nasce com permissão só do dono (700), e o banco também (600)
- Limite conhecido, escrito no README: outro programa do mesmo computador consegue abrir a página
- **Dados pessoais:** o repositório é público. Nenhum registro real, nome, e-mail ou pasta de usuário entra em código, teste, documento, PR ou comentário. Também não se copia registro de `~/.claude` da máquina onde os agentes trabalham, nem um trecho. Só exemplos inventados

## 8. Qualidade
Testes com cobertura mínima de 80% das linhas.

| O quê | Limite |
|---|---|
| Página do dia, com 5.000 ações no dia e 200.000 no banco, 5 pedidos ao mesmo tempo | 95% em até 300 ms |
| Busca, com 50.000 mensagens, 5 pedidos ao mesmo tempo | 95% em até 300 ms |
| `buscar_conversas` pelo MCP, nas mesmas condições | 95% em até 400 ms |
| Primeira leitura de 200 MB de registros | até 60 s, com as páginas respondendo em até 1 s |
| Memória na primeira leitura | funciona com `-Xmx512m` |
| Rodada sem nada novo, com 500 arquivos | até 1 s |

- Visual: tons escuros de cinza, uma cor de destaque (azul) e laranja só para falha e aviso, letra do próprio computador, blocos de cantos arredondados e números grandes. Sem animação
- As páginas funcionam em tela de 390 pixels de largura, só com o teclado e com leitor de tela (título, rótulos, contraste), em português do Brasil
- Duas cópias do programa com o mesmo banco: a segunda sai com uma mensagem clara, sem estragar o banco
- Desligar à força no meio da leitura não corrompe o banco nem perde registro

## 9. Perguntas em aberto
Nenhuma.
