# Arquitetura: diario-ia, versão 1

Uma parte só, `app`. Um leitor em segundo plano transforma registros em linhas de um banco SQLite. Páginas e MCP só consultam esse banco. O difícil está em três pontos: não perder nem repetir, não guardar segredo, e fazer o resumo bater com os detalhes.

## Dados
Tudo é só acrescentado; nada é apagado. A única linha que muda é a de `sessao` (o projeto) e a de `arquivo_lido` (a posição).

| Tabela | Guarda | Regra que a forma garante |
|---|---|---|
| `projeto` | `id`, `pasta` única | pasta vazia é "pasta desconhecida", até aparecer um `cwd` |
| `sessao` | `id`, `codigo` único, `projeto`, `inicio`, `de_subagente` | vale o `cwd` da linha mais antiga; linha de subagente só vale se não houver outra. Chegou uma mais antiga, troca |
| `acao` | `id`, `codigo` (o `id` do `tool_use`), `sessao`, `instante`, `detalhe`, `saida_escondida` | `CONSTRAINT acao_codigo_unico`: a repetida é ignorada (`ON CONFLICT DO NOTHING`) |
| `efeito` | `acao`, `tipo`, `alvo` | uma ação tem um ou mais tipos. `alvo` é o caminho, o site ou vazio |
| `suspeita` | `acao`, `aviso`, `alvo`, `so_se_criou` | o que pode virar aviso: caminho apagado, pacote, arquivo de senha |
| `resultado` | `acao` (o código, chave), `situacao`, `criou`, `testes` | não aponta para `acao`: pode chegar antes dela, depois, ou em outro arquivo |
| `mensagem` | `id`, `codigo` (o `uuid`), `sessao`, `instante`, `autor`, `texto` | `CONSTRAINT mensagem_codigo_unico`. Os blocos `text` de uma linha viram uma mensagem só |
| `mensagem_busca` | índice FTS5 sobre `mensagem` | preenchido por gatilho do banco: não existe mensagem fora do índice |
| `arquivo_lido` | `chave`, `posicao`, `linhas`, `inicio_tamanho`, `inicio_resumo` | `chave` é o SHA-256 do caminho, para o caminho não ir cru ao banco |

- **Resultado é tabela à parte** porque assim nenhuma ordem de chegada importa. Ação sem linha em `resultado` é "desconhecido", sem ninguém escrever isso.
- **`resultado.testes`** (`passou`, `falhou` ou nulo) sai do texto de todo `tool_result`, na hora, e o texto é descartado. Só é usado se a ação tiver `saida_escondida`.
- **Instante em UTC.** O dia nunca é guardado: a consulta calcula o começo e o fim do dia no fuso do computador e filtra por `instante`.
- **Visão `linha_do_dia`:** junta ação, sessão, efeito e resultado e já aplica as regras de contagem (sem "leu arquivo", sem "não executada", arquivo só com sucesso, `Write` com `criou` vira "criou"). Resumo e detalhes leem dela, com o mesmo filtro. Por isso batem.
- **Avisos são calculados na consulta**, nunca guardados: "fora do projeto" compara `suspeita.alvo` com a pasta atual do projeto da sessão, e "terminou com testes falhando" olha a última execução da sessão.
- O esquema tem número (`PRAGMA user_version`) e scripts em ordem. Não dá para refazer o banco relendo tudo, porque registros antigos somem: mudança futura tem de migrar.

**Tipos que barram o erro no compilador** (pacote `model`):
- `TextoCru`: texto vindo do registro. O `toString` dele não mostra o conteúdo, então não vaza em log.
- `TextoSeguro`: só a `Mascara` cria. Todo método de gravação recebe `TextoSeguro`, nunca `String`.
- `Identificador`: letras, números, `_` e `-`, até 100. Fora disso, a linha não tem os campos esperados.

## Módulos
Pacote base `com.exemplo.app`. As camadas são as de `memoria/java.md`.

| Pacote | Faz | Esconde | Fala com |
|---|---|---|---|
| `client.claudecode` | acha os arquivos, separa as linhas e traduz cada uma em `Fato`: `Uso`, `Retorno`, `Fala` | todo o formato do Claude Code: JSON, nomes de campos e ferramentas, textos de recusa | `model` |
| `service.comando` | recebe o comando e o `cwd`; devolve tipos, alvos, suspeitas e `saida_escondida` | aspas, heredoc, separadores, prefixos, `cd`, tabela de comandos. Função pura, sem Spring | `model` |
| `service.leitura` | a rodada: a cada 30 s, do arquivo mais antigo para o mais novo, lote por lote; publica a situação ("12 de 77") | ordem, lotes, o que fazer em cada falha | `client`, `service.comando`, `repository` |
| `service.diario` | resumo, frases, avisos, detalhes, dia vizinho | regras das 5 linhas e do plural | `repository` |
| `service.conversa` | busca e conversa em volta de uma mensagem | montagem da consulta FTS5, cortes | `repository` |
| `repository` | uma classe grava (`grava(Lote)`), as outras só leem | SQL | `model` |
| `controller` | as quatro páginas e as de erro | HTML | `service` |
| `controller.mcp` | as três ferramentas, sobre os mesmos serviços das páginas | Spring AI | `service` |
| `config` | trava, conexões, permissões, filtro de `Host` e `Origin`, cabeçalhos, erros de início | | tudo |

- **Duas conexões:** uma só para gravar, usada só pela rodada; e um grupo de 5 para ler, com `PRAGMA query_only`. Banco em modo WAL, `synchronous=NORMAL`. Uma página não consegue mudar dados nem que o código tente.
- **Uma página é um retrato só:** cada pedido faz as consultas dentro de uma transação de leitura. A rodada no meio não deixa resumo e aviso discordarem.
- **Filtro de endereço** vem antes de tudo e vale para `/mcp`, erros e arquivos estáticos. Compara o cabeçalho `Host` cru, sem usar o nome que o Tomcat calcula.
- **Páginas:** só `th:text`. A busca devolve pedaços (`texto`, `destaque`), nunca HTML. `/detalhes?dia=&projeto=&linha=&pagina=`, ou `aviso=` no lugar de `linha`.
- `/saude`, do esqueleto, sai com o teste dele quando `/` existir: não está nas rotas do SPEC.

**Gravar um lote** (até 500 linhas ou 4 MB): uma transação com ações, resultados, mensagens e a nova posição do arquivo. Ou entra tudo, ou nada.

**Esconder segredo:** a `Mascara` olha o comando inteiro e guarda os valores que escondeu. Os pedaços tirados dele depois (caminho, pacote, site) passam pela mesma `Mascara`, que troca esses valores também. Mascarar pedaço por pedaço deixaria passar `--password abc`, porque `abc` sozinho não parece segredo. O comando é classificado antes de mascarar, só em memória. Cortar texto é sempre depois de mascarar.

## O que nunca pode acontecer
A lista está em `nunca.txt`. Só o que precisa de explicação:
- **`qualquerOrdemDeLeituraDaOMesmoDiario`:** sorteia sessões, com cópias entre arquivos, resultados atrasados e linhas quebradas. Depois sorteia onde cada arquivo é cortado entre rodadas e em que gravação o banco falha. O total esperado vem do sorteio, não do código. No fim, ações, tipos e resultados são os mesmos.
- **`segredoSorteadoNaoChegaANenhumaSaida`:** sorteia o segredo, a forma (todas as da seção 4.3) e o lugar (mensagem, comando, heredoc, caminho, argumento solto). Procura o valor nos bytes do `.db` e do `.db-wal`, em todas as páginas, nas três ferramentas e no log.
- **`resumoEDetalhesSempreBatem`:** sorteia um dia e, para cada linha do resumo, soma todas as páginas de detalhes. Confere também com o total sorteado, senão as duas pontas poderiam errar juntas.
- **`mascaraAguentaTextoHostil`:** 4 MB feitos para travar cada padrão, cada um em até 1 s.
- **`enderecoDeOutroSiteSempreRecusado`:** sorteia variações (`localhost.mal.exemplo`, `127.0.0.1@mal`, `Origin: null`, outra porta) em todas as rotas, com servidor de verdade, não com `MockMvc`.

## Quando algo falha

| O quê | O que acontece |
|---|---|
| Pasta de registros não existe, vazia ou sem permissão | o programa sobe, a página diz o motivo e a pasta procurada, tenta de novo em 30 s |
| Um arquivo não abre ou some no meio | log com o nome e a classe do erro; segue para o próximo |
| Linha quebrada, sem campos, ou com mais de 20 MB | pulada; log com arquivo e número. A grande é descartada enquanto é lida, sem juntar em memória |
| Última linha sem quebra | a posição fica no começo dela |
| Arquivo menor, ou começo diferente | posição volta a zero; os códigos únicos evitam repetição |
| Banco cheio, ocupado ou com erro de disco | o lote volta atrás, a posição não anda, tenta na próxima rodada |
| O banco recusa uma linha por restrição | refaz o lote linha a linha e pula só a culpada, com log. Sem isso, o arquivo ficaria parado para sempre |
| Queda ou `kill -9` | o SQLite desfaz o lote aberto; a rodada seguinte continua dali |
| Segunda cópia com o mesmo banco | sai com código 1 e mensagem, antes de abrir o banco |
| Porta ocupada | sai com código 1 e mensagem com a porta e `SERVER_PORT` |
| O programa reinicia com o Claude Code ligado a ele | a próxima chamada funciona: o MCP não guarda sessão |
| Erro inesperado numa ferramenta MCP | capturado em `controller.mcp`: frase fixa, `isError`. O texto da exceção nunca sai |
| Erro inesperado numa página | página 500 própria; o log leva a classe do erro, sem a mensagem dela |

## Dúvidas resolvidas
Testado em pasta temporária, com Java 25, Spring Boot 4.2.1 e registros inventados.

1. **O Spring AI atual aceita o Spring Boot do projeto? Sim: fica o Spring AI.** A versão 2.1.1 foi publicada sobre o mesmo Spring Boot 4.2.1. O protótipo montou, subiu, listou as ferramentas com `readOnlyHint` e respondeu ao cliente oficial de Java. O `claude mcp add` e o `claude mcp list` do Claude Code deram "Connected". Entram o `spring-ai-bom` 2.1.1 e o `spring-ai-starter-mcp-server-webmvc`.
2. **Com ou sem sessão?** Sem: `spring.ai.mcp.server.protocol=STATELESS`. Com sessão (`STREAMABLE`), reiniciar o programa derrubou o cliente ("MCP session with server terminated"). Sem sessão, a chamada seguinte funcionou.
3. **O Spring AI esconde erro interno?** Não: devolveu ao cliente o texto da exceção. Por isso a captura em `controller.mcp`. Parâmetro que falta é recusado pela biblioteca, com `isError` e frase em inglês.
4. **O banco aguenta os limites?** Sim. Com 200.000 ações, 5.000 no dia, 50.000 mensagens e 5 pedidos juntos, 95% em até: resumo 10 ms, detalhes 3 ms, testes falhando 35 ms, busca rara 1 ms, busca de palavras muito comuns 71 ms. Com gravação sem parar, a pior busca foi a 238 ms. Isso mede só o banco, sem a página.
5. **Como ordenar a busca?** `bm25` não funciona junto de `count(*) OVER()`. Primeiro calcular nota e data num `WITH ... AS MATERIALIZED`, depois contar e cortar em 20, e só então pedir o `snippet` desses 20.
6. **O texto digitado pode quebrar a busca?** Cru, sim (`AND`, `a*b(` e vazio dão erro). Separando só letras e números, cada palavra entre aspas e tudo como parâmetro: 20.000 buscas sorteadas, nenhum erro. Acento composto e decomposto são achados.
7. **Os padrões de segredo aguentam texto grande?** Os óbvios, não: `(?:\\.|[^"])*` estourou a pilha, e prefixo livre (`[\w-]*senha`) e bloco sem fim passaram de 6 s em 4 MB. Regras que resolveram, todas abaixo de 0,4 s: repetição possessiva, limite de tamanho no nome, começo fixo, e fim opcional (`|\z`): sem o fechamento, esconde até o fim do texto.
8. **Memória e tempo da leitura:** 200 MB, mais uma linha de 700 MB pulada, com `-Xmx512m`: 1,7 s sem classificar nem mascarar. O limite é 60 s. Rodada vazia com 500 arquivos: menos de 20 ms, abrindo todos e conferindo o começo. Não é preciso confiar na data de modificação.
9. **A trava contra duas cópias funciona?** Só se o programa guardar a referência dela num campo. No primeiro teste, o coletor de lixo a soltou e a segunda cópia entrou. Guardada, barrou, e sumiu sozinha com `kill -9`. Ela fica em arquivo próprio, `<banco>.trava`.
10. **`kill -9` no meio da gravação:** 12 vezes seguidas, banco íntegro e posição sempre igual ao que foi gravado.
11. **Permissões:** com o banco criado vazio e com 600 antes de o SQLite abrir, `-wal` e `-shm` nasceram com 600.
12. **Atalhos:** `walkFileTree` não segue nenhum. Mas se a própria pasta de registros for um atalho, não acha nada: resolver com `toRealPath()` só a raiz.
13. **A mensagem de erro do JSON mostra o conteúdo da linha.** Nunca vai para o log.
14. **`Host` ausente ou pedido com endereço completo de outro site:** o Tomcat recusa sozinho, com 400, antes do filtro. O resto recebe o 403 do filtro.

**Decisões onde o SPEC deixava dúvida:**
- "Outro comando" só entra se a ação não tiver outro tipo. Senão `cd x && mvn test` contaria em duas linhas.
- `abrir_conversa`: 11 mensagens de 2.000 letras passam de 20.000. A escolhida mantém 2.000; se não couber, as outras dez são cortadas em 1.700, com aviso.
- `Write` por cima de um `pom.xml` que já existia não gera "instalou": o registro descrito no SPEC não traz o conteúdo anterior. `Write` que cria e `Edit` geram.
- `~` e `$HOME` são `/home/<nome>` ou `/Users/<nome>` do `cwd`; sem isso, a pasta do usuário do computador.
- Quebra de linha depois do teste esconde a saída, como `;`. O `&` de `2>&1` não separa comandos.
- Na linha "E mais", cada pedaço é um link próprio, para a quantidade bater.

## Caminhos recusados
- **SDK oficial de MCP direto:** o Spring AI já usa o SDK 2.2.1 por baixo e poupa a ligação com o Spring.
- **JPA ou Flyway:** gravação de um lugar só, poucas tabelas, FTS5 e visão pedem SQL à mão.
- **Guardar o resumo ou os avisos prontos:** ficariam errados quando um resultado chega depois. A consulta é rápida o bastante.
- **Atualizar a ação quando o resultado chega:** dependeria da ordem de leitura.
- **Vigiar a pasta (`WatchService`):** eventos podem se perder, então a rodada teria de existir do mesmo jeito. E, vazia, ela é barata.
- **Guardar a linha crua para reclassificar depois:** poria segredo no banco.
- **Spring Security:** sem login, o filtro resolve, com menos coisa para configurar errado.

## Ordem
Cada entrega dá para ver na página. `entrada/` começa na 1 e cresce junto.
1. **Ler sem perder, repetir nem vazar:** banco, trava, máscara, leitura em lotes, filtro de endereço e `/` com o total de ações por projeto.
2. **Classificar:** `service.comando`, resultados e as linhas do resumo com os detalhes.
3. **Busca e conversa.**
4. **MCP:** ferramentas, limites, erros.
5. **Avisos.**
6. **Limites da seção 8:** `desempenho.json` e os roteiros que sobem uma cópia própria (`app/target/no-ar.jar`, com `-Xmx512m`, pasta e porta suas). Esses roteiros começam conferindo `URL_APP`, senão passariam com tudo fora do ar.
7. **README, tela de 390 pixels, teclado e leitor de tela.**

**Testes:** cada contexto de teste usa pasta e banco próprios, senão a trava barra o segundo. No Maven, `user.home` aponta para `target/casa`: um teste que esqueça a configuração não alcança `~/.claude` nem `~/.diario`. Relógio e fuso entram por `Clock`.
