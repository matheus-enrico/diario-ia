# Diário de IA

Mostra o que o Claude Code fez no seu computador: um resumo de cada dia por projeto, os avisos do que merece atenção e uma busca nas conversas antigas. Tudo fica no seu computador, e o próprio Claude Code pode consultar o diário.

Funciona no macOS e no Linux. Os comandos abaixo são os mesmos nos dois; onde há diferença, está escrito.

## 1. O que instalar

- **Git**, para baixar o projeto.
- **Java 25 (JDK)**. Baixe em <https://adoptium.net>. No macOS com Homebrew, também serve `brew install --cask temurin@25`.

Confira:

```sh
java -version
```

A primeira linha tem de dizer `25`. O Maven não precisa ser instalado: o `./mvnw`, que vem no projeto, baixa o certo.

## 2. Montar

```sh
git clone https://github.com/matheus-enrico/diario-ia.git
cd diario-ia/app
./mvnw -DskipTests package
```

Na primeira vez, ele baixa as bibliotecas da internet e demora alguns minutos. No fim, o programa está em `target/app-0.0.1-SNAPSHOT.jar`.

Daqui em diante, todos os comandos são dados dentro da pasta `diario-ia/app`.

## 3. Experimentar com os exemplos

A pasta `entrada/` traz registros inventados. Este comando mostra o programa com eles, numa porta e num banco só dos exemplos, sem tocar no seu diário de verdade:

```sh
PASTA_ENTRADA=../entrada SQLITE_ARQUIVO="$HOME/diario-exemplo/diario.db" SERVER_PORT=8081 java -jar target/app-0.0.1-SNAPSHOT.jar
```

Abra <http://localhost:8081/?dia=2026-12-23>. Os exemplos vão de 18 a 23 de dezembro de 2026: use "Dia anterior" para ver os outros dias, clique numa linha para ver os detalhes, e busque por `token`. O terminal avisa que pulou uma linha: ela está quebrada de propósito, para mostrar que uma linha ruim não esconde as outras.

Pare com `Ctrl+C`. Para apagar o banco dos exemplos:

```sh
rm -r "$HOME/diario-exemplo"
```

## 4. Rodar com os seus registros

```sh
java -jar target/app-0.0.1-SNAPSHOT.jar
```

Quando aparecer "Diário de IA no ar", abra <http://localhost:8080>. Na primeira vez, a página diz quantos arquivos já leu. Depois, o programa procura novidades a cada 30 segundos: recarregue a página para ver.

O programa funciona enquanto o terminal estiver aberto. **Para parar**, use `Ctrl+C` nele. Pode parar a qualquer momento: ao ligar de novo, ele continua de onde estava.

## 5. Ligar ao Claude Code

Com o programa rodando, em outro terminal:

```sh
claude mcp add --transport http --scope user diario http://127.0.0.1:8080/mcp
claude mcp list
```

O `diario` tem de aparecer como conectado (`Connected`). O `--scope user` faz valer em todos os seus projetos. Abra uma conversa nova e pergunte, por exemplo: "procure no diário como resolvemos o erro do login".

O Claude Code ganha três ferramentas, todas só de leitura:

| Ferramenta | Para quê |
|---|---|
| `buscar_conversas` | achar trechos de conversas antigas |
| `abrir_conversa` | ler as mensagens em volta de um trecho |
| `resumo_do_dia` | ver o resumo e os avisos de um dia |

Para desligar do Claude Code:

```sh
claude mcp remove --scope user diario
```

## 6. Mudar a porta e as pastas

| O quê | Variável | Se você não disser nada |
|---|---|---|
| Porta | `SERVER_PORT` | `8080` |
| Pasta de registros do Claude Code | `PASTA_ENTRADA` | `~/.claude/projects` |
| Arquivo do banco | `SQLITE_ARQUIVO` | `~/.diario/diario.db` |

Escreva a variável antes do comando:

```sh
SERVER_PORT=8081 java -jar target/app-0.0.1-SNAPSHOT.jar
```

Mudou a porta? Desligue do Claude Code e ligue de novo, com a porta nova no endereço. Se a porta estiver ocupada, ou se outra cópia já usar o mesmo banco, o programa não liga e diz o que mudar.

## 7. Apagar os dados

Pare o programa e apague a pasta do banco:

```sh
rm -r "$HOME/.diario"
```

Isso apaga só o diário, e não os registros do Claude Code. Se ligar o programa de novo, ele relê os registros que ainda existirem. O Claude Code apaga os antigos com o tempo: o que só estava no diário não volta.

## O que ele lê e o que ele guarda

- **Lê** os arquivos `.jsonl` de `~/.claude/projects`, onde o Claude Code grava as conversas. Nunca altera nem apaga nada ali.
- **Guarda**, no banco `~/.diario/diario.db`:
  - as ações da IA: hora, tipo, resultado, e o comando, o caminho do arquivo ou o nome do site;
  - o que você escreveu e as respostas em texto da IA;
  - a pasta de cada projeto e até onde cada arquivo já foi lido.
- **Não guarda** o conteúdo dos arquivos, a saída dos comandos nem o pensamento da IA.
- O banco não tem senha nem criptografia. A pasta `~/.diario` nasce com permissão só para o seu usuário.

### Nada é enviado para fora

O programa não faz nenhum pedido à internet e só atende o próprio computador, em `127.0.0.1`. A internet é usada só para montar, no passo 2.

**Atenção ao ligar no Claude Code:** os trechos que as ferramentas devolvem entram na conversa e, como tudo o que está nela, vão para o modelo do Claude Code. Ou seja: pelo Claude Code, partes de conversas antigas saem do seu computador. Se não quiser isso, use só as páginas e pule o passo 5.

### Senhas e chaves

Antes de guardar, o programa troca senhas, tokens e chaves por `[OCULTO]`. Ele reconhece formas conhecidas, como `senha=...`, `--password ...`, `Authorization: Bearer ...` e chaves com começo conhecido. **Isso não garante esconder tudo:**

- um segredo escrito de um jeito que ele não conhece é guardado como está;
- um valor curto é escondido onde a forma é reconhecida, mas, se aparecer solto em outro ponto, continua visível ali.

## O que ele não faz

- Só aparece o que o Claude Code registrou. O que você fez à mão, ou em outra ferramenta, não está no diário.
- A busca é por palavras, e não por assunto. O começo de uma palavra vale a partir de 3 letras, e número só inteiro: "autentica" encontra "autenticação", mas "bug de autenticação" não encontra "erro no login". Acentos e maiúsculas não importam.
- Apagar por variável não gera aviso: em `rm -rf "$PASTA/x"`, não dá para saber que pasta era.
- Outro programa do mesmo computador consegue abrir a página. Ela não pede senha.
- Os avisos ajudam a olhar, mas não impedem nada: quando aparecem, a ação já aconteceu.
