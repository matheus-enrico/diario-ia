# Decisões

O que o MAESTRO decidiu sem perguntar, porque o SPEC não respondia. As mais importantes primeiro, em cada versão.

<!-- Formato:
## versao-1
### Saldo sai como texto, e não número (#4)
Dúvida: ... Escolha: ... Motivo: ... Alternativa: ... Fácil de desfazer: sim.

### Pendências
- #8 parada: o que falta, e o que o dono precisa decidir.
-->

## versao-1

### Servidor MCP com o Spring AI 2.1.1, sem sessão (arquitetura)
Dúvida: Spring AI ou o SDK oficial de MCP para Java. Escolha: Spring AI, no modo sem sessão (`STATELESS`). Motivo: foi publicado sobre o mesmo Spring Boot 4.2.1 do projeto, e num protótipo o cliente oficial de Java e o Claude Code conectaram. Com sessão, reiniciar o programa derrubava o cliente. Alternativa: o SDK direto, que o Spring AI já usa por baixo. Fácil de desfazer: sim.

### Ação não executada aparece à parte, fora da contagem (arquitetura)
Dúvida: o SPEC pede que ela apareça nos detalhes, mas também que a quantidade dos detalhes bata com a da linha. Escolha: os detalhes mostram primeiro as ações contadas e, depois, o grupo "Não executadas". Arquivo que falhou ou está desconhecido vai no grupo "Sem sucesso". Se não houver linha no resumo, o bloco do projeto traz o link "Fora da contagem", sem número. Alternativa: não mostrar. Fácil de desfazer: sim.

### `Write` por cima de um `pom.xml` que já existia não avisa "instalou" (arquitetura)
Dúvida: como saber se a dependência é nova. Escolha: só avisam o `Edit` que acrescenta dependência e o `Write` que cria o arquivo. Motivo: o registro descrito no SPEC não traz o conteúdo anterior, e a regra é nunca adivinhar. Alternativa: avisar sempre, com alarme falso. Fácil de desfazer: sim.

### Valor curto só é escondido onde a forma é reconhecida (arquitetura)
Dúvida: o que fazer com um segredo como `ana`, que também é parte de `/home/ana`. Escolha: esconder aquela posição, e não toda repetição da palavra. Valor de 8 letras ou mais, com letra e número, é escondido em toda repetição no mesmo texto. Motivo: trocar toda repetição estragava caminhos e gerava aviso falso. O README diz esse limite. Fácil de desfazer: só para registros ainda não lidos.

### Para comparar caminhos, o banco guarda um resumo SHA-256 do caminho sem máscara (arquitetura)
Dúvida: como saber se algo está fora do projeto quando o caminho foi mascarado. Escolha: guardar os primeiros 128 bits do SHA-256; o texto guardado continua mascarado. Limite: quem já tiver o banco poderia adivinhar, por tentativa, um segredo curto que faça parte de um caminho. Fácil de desfazer: não, depois que houver dados: muda o banco.

### Escolhas menores (arquitetura)
- "Outro comando" só conta se a ação não tiver outro tipo; senão, `cd x && mvn test` apareceria em duas linhas.
- Em `abrir_conversa`, a mensagem escolhida mantém até 2.000 letras, e as vizinhas dividem o que sobra das 20.000, com aviso de corte.
- `~` e `$HOME` são a pasta `/home/<nome>` ou `/Users/<nome>` do `cwd`; sem isso, a pasta do usuário do computador.
- Sites se contam como arquivos: um site por linha nos detalhes, com todas as ações dele dentro. Os outros tipos contam por ação.
- No log, a mensagem de qualquer biblioteca é trocada por um aviso fixo com a classe do erro, porque ela pode trazer conteúdo de registro. Em troca, investigar um defeito de biblioteca fica mais difícil.
- Quebra de linha depois do teste esconde o resultado, como `;`.
- Dia só com leituras não é "dia sem ações": a página diz que a IA só leu arquivos.

### `cwd` só de linhas `user` e `assistant`; no empate de horário, a menor chave (#3)
Dúvida: de que linhas tirar a pasta da sessão, e o que fazer quando duas têm a mesma hora. Escolha: só dos dois tipos que o SPEC descreve; no empate, a menor chave da pasta. Motivo: o SPEC manda ignorar os outros tipos, e o desempate dá o mesmo diário em qualquer ordem de leitura. Alternativa: a primeira lida, que dependeria da ordem. Fácil de desfazer: só para registros ainda não lidos.

### Sugestões da revisão da #3 viraram critérios da #4 e da #7 (#3)
Dúvida: devolver já ao DEV ou deixar para depois. Escolha: deixar para as issues que mexem nesses pontos. São o nome "Diário de IA" na página, `content` que não é texto nem lista, segredo em nome de arquivo no log e valor com aspas escapadas. Nenhuma quebra critério da #3. Fácil de desfazer: sim.

### Banco de outra pessoa, aberto a outros, impede o programa de ligar (#4)
Dúvida: o SPEC diz que o banco nasce com 600, mas não o que fazer com um que já existia aberto. Escolha: se é da própria pessoa, passa a 600 ao ligar; se é de outra, o programa sai e pede outro arquivo em `SQLITE_ARQUIVO`. A pasta que já existia nunca é mudada. Motivo: ninguém mais pode ler o diário. Limite: apontar por engano para um arquivo comum seu também o deixa com 600, sem tocar no conteúdo. Alternativa: só avisar no log. Fácil de desfazer: sim.

### Pedido malfeito recebe a página genérica do Tomcat (#4)
Dúvida: a página de erro própria vale também para o pedido que o Tomcat recusa sozinho, como o sem `Host`? Escolha: não; ele leva os cabeçalhos de proteção, mas o corpo é o do Tomcat, em inglês. Motivo: navegador não envia pedido assim, e a issue aceita o 400 dele. Fácil de desfazer: sim.

### Texto difícil com segredo é escondido por inteiro, por decisão do dono (#7)
Dúvida: depois de 4 voltas, cada revisão achava outra combinação de aspas, YAML e lista em que o segredo escapava. Decisão do dono, em comentário na #7: simplificar e, na dúvida, esconder mais.
- **Caso simples:** forma da seção 4.3 sem aspas dentro de aspas, sem aspas escapadas, sem YAML de várias linhas e sem lista. Só o valor vira `[OCULTO]`, e o resto, com o comando seguinte, fica à vista.
- **Caso difícil:** qualquer forma de segredo no mesmo texto que um desses, ou sem certeza de onde o segredo termina. O texto inteiro vira `[OCULTO]`.
- **Sem segredo no texto:** nada muda.
- A ação continua contada, na linha certa. Efeito, resultado e chaves de comparação são calculados antes de esconder.

Combinação difícil escondida por inteiro não é erro. Segredo à vista, texto que trava e texto comum escondido são. Alternativa: mais uma volta só com os quatro erros. Fácil de desfazer: só para registros ainda não lidos.

Continua valendo o limite do SPEC (4.9): a troca reconhece formas conhecidas e não garante tudo. Valor montado por variável, por pedaços colados (`"a"'b'\c`) ou por outro programa pode sobrar em parte.

Escolhas dentro da regra:
- Seguem a letra da seção 4.3 e perdem o valor, mesmo sem segredo: `max_tokens: 4096`, `token == null`, `http://localhost:5173/@vite/client` e o endereço com porta e um e-mail na consulta (`http://localhost:8080/usuarios?email=...`).
- Um `[` de teste do terminal conta como lista: `[ "$PWD" = /x ] && PWD=x` some inteiro.
- Ler a pasta atual, com `$PWD` ou `$(pwd)`, não é dar nome a uma senha: `docker run -v "$(pwd)":/app` fica igual.
- Some o texto inteiro quando o valor não é o que vem logo depois do sinal: há um tipo no meio (`token: string = "x"`, `var token *string = x`), mais de um valor (`token = a || "x"`, `user, token = "ana", "x"`) ou o valor está na linha de baixo (`token:`) ou no campo ao lado (`name: TOKEN` e `value: x`).
- O `-u` só é do curl até o comando dele acabar, em `&&`, `||`, `;`, `|`, `&` ou quebra de linha, fora de aspas e de parênteses. Um `&` colado dos dois lados não conta, porque pode ser de um endereço sem aspas (`?a=1&b=2`), nem a quebra de linha antes de um traço, que é opção ou item de lista.
- Se há um segredo depende só do que está em volta dele: o nome, o sinal e um valor depois. O estado das aspas só escolhe entre trocar o valor e esconder o texto inteiro. Com aspa que talvez não seja do terminal (`don't`, `5"`, `$'...'`) ou que não fecha, qualquer segredo esconde o texto inteiro.
- Com uma aspa dessas e um `curl` no texto, não dá para saber onde o comando dele acaba: um `-u a:b` de outro programa, como o `rsync`, também some com o texto inteiro. A hora do `date -u +%H:%M` e os números do `docker -u 1000:1000` ficam.
- Numa pergunta em várias linhas com uma aspa dessas (`"don't` numa linha e `Senha:"` na outra), o texto inteiro some.
- `pwd: $(pwd)` e `PWD=$PWD` ficam iguais: o valor é a pasta atual.
- `Authorization` só é garantido com `Bearer` e `Basic`, como o SPEC pede. Em outros esquemas pode sumir só a primeira palavra.

O dono mudou depois o que encerra a tarefa (topo da #7): só reprova segredo de forma escrita na 4.3 à vista num comando que alguém escreveria de verdade, texto que trava a leitura e mudança nos três exemplos de texto comum do SPEC. Esconder demais em outro texto, caso só de sorteio e forma fora da 4.3 são limites conhecidos.

Limites conhecidos, para o README (#19). Ficam à vista, porque a 4.3 só lista nome com `=` ou `:` e opções de comando:
- `aws configure set aws_secret_access_key x`, `npm config set ..._authToken x`, `gh secret set NOME --body x`, `sshpass -p x`, `redis-cli -a x`, `ALTER USER ... PASSWORD 'x'`, `<password>x</password>`, `#define TOKEN "x"`, `token <- "x"`, `Map.of("password", "x")`, `set -x PASSWORD x` do fish, `jq --arg senha x` e `a senha é: x`.
- Nome com ponto (`api.key=x`), sinal codificado (`token%3Dx`), `curl` guardado numa variável (`$C -u ana:x`) ou lendo a senha de outro lugar (`curl -K -`).
- `curl -d '...; ...' -u ana:x` dentro de outro comando entre aspas, com aspas escapadas na senha e aspas que não fecham antes (`# the '90s`) e depois (`# 5" de tela`): 2 casos em 3 milhões de sorteios.
- Um texto colado em duas linhas (`"a" \` e, embaixo, `"b"`).

Somem sem ter segredo, pela regra do dono de nome sensível junto de lista ou YAML, ou por seguirem a letra da 4.3: `const [token, setToken] = useState("")`, `secretKeyRef:` com `name:` embaixo, `awk '/token:/ ...'` e `rg 'Authorization: Bearer'`. Um `git -c credential.helper= push` perde o `push`. Em HCL, `default = "x"` some se o nome da variável é sensível.

### O esquema inicial do banco muda no próprio `001.sql` até a primeira entrega (#7)
Dúvida: criar uma migração para as colunas e tabelas novas, ou mudar o esquema inicial. Escolha: mudar o inicial. Motivo: nenhuma versão foi entregue, então não há banco de ninguém para converter. Depois da entrega, toda mudança tem de migrar. Fácil de desfazer: sim.

### Escolhas menores da #7
- Site conta mesmo se o acesso falhou: o SPEC só exige sucesso para arquivos.
- A linha do último tipo diz "Rodou 3 outros comandos".
- Dia só com ações recusadas ou alterações que falharam diz "Nada deste dia entrou no resumo" e continua na navegação.
- Coisa colada depois de um segredo sem aspas (`SENHA=abc;meu-script x`, `?token=abc&x=1`) pode ser parte dele: some o texto inteiro.

### Como os comandos são classificados (#10)
Dúvida: a tabela da seção 4.2 não diz tudo o que pode vir em volta de um comando. Escolhas, todas pelo lado do "outro comando":
- Vale a letra da tabela: `npm ci`, `yarn install`, `yarn build`, `npm run test:unit`, `uv run pytest`, `xargs rm`, `bash -c "rm x"` e `docker exec app mvn test` são "outro comando". `make test` é "compilou", e `git clean -n` e `git rm --cached` são "apagou".
- Além dos prefixos do SPEC, são ignorados `timeout`, `nohup`, `nice` e as palavras do terminal (`if`, `do`, `then`, `{`...). `command` não, por causa de `command -v make`.
- O que está em `$(...)`, em crase ou é um programa escrito entre aspas não é classificado.
- Site de nome incerto, como `https://$SERVIDOR/x`, não conta. O valor de opções como `-H`, `-d`, `-e` e `-x` também não.
- O mesmo site duas vezes num comando é um acesso só. Se o texto do comando some inteiro por causa de um segredo, o nome do site também some, mas continua contado.

Alternativa: ampliar a tabela, o que é mudar o SPEC. Fácil de desfazer: só para registros ainda não lidos.

### O que conta como resumo de testes na saída (#10)
Dúvida: que linhas provam que os testes passaram quando o comando escondeu o código de saída. Escolha: só a linha inteira, na forma exata da ferramenta; qualquer falha vence. No Maven, "passou" exige a linha do total (`Tests run: ...`): `BUILD SUCCESS` sozinho não basta. No Gradle vale `BUILD SUCCESSFUL in 3s`, porque ele não escreve outra coisa. A leitura fica em `model.SaidaDeTestes`, chamada ao traduzir o registro: assim a saída nunca sai de `client`. Se um comando roda testes duas vezes e só um dos resultados foi escondido, valem os resumos. Fácil de desfazer: só para registros ainda não lidos.

### Escolhas menores da #10
- Um teste só, de resultado incerto, diz "Rodou os testes 1 vez: resultado desconhecido"; em vários, "1 com resultado desconhecido".
- "Fora da contagem" mostra uma vez a ação que faria várias coisas, com todos os tipos. O bloco que só tem esse link vem depois dos outros.
- `pagina=0`, vazia ou mal escrita é 404, como a página fora do limite.
- Leitura recusada também aparece em "Não executadas" dos detalhes de arquivos.

Limites conhecidos:
- `mvn verify -DskipTests` conta como "rodou testes", pela letra da tabela.
- `case` dentro de `$(...)` e `((` abrindo dois grupos de comandos podem ser lidos errado: vira "outro comando" ou um tipo a mais.
- `go test ./... | head` mostra só parte dos pacotes: se a falha ficou de fora, diz que passou.
- Com `mvn test | tail -5`, o total costuma ficar de fora, e o resultado é "desconhecido".

### Escolhas da busca e da conversa (#13)
- "Ver mais antes" e "Ver mais depois" aumentam o pedaço à mostra de 10 em 10, e a página abre na mensagem que estava na ponta. Alternativa: trocar de página, perdendo a escolhida de vista. Fácil de desfazer: sim.
- Mensagens da mesma hora ficam na ordem do código (`uuid`), e não na do arquivo: a ordem de leitura não pode mudar a conversa.
- Data errada, datas trocadas e texto longo respondem 400, com o formulário preenchido. Texto sem palavra responde 200 e pede uma. Projeto que não existe é 404.
- Com data mal escrita, os campos de data viram campos de texto: o navegador apagaria uma data que não existe.
- As 200 letras contam cada emoji simples como uma, sem os espaços das pontas.
- Linha com texto e sem `uuid` válido é pulada inteira, com aviso no log, como a que não tem `sessionId`.
- `mascaraAguentaTextoHostil` foi dividido em dois testes. No GitHub, a soma dos casos passou uma vez do prazo de 5 minutos, sem nenhum caso lento. Os casos, o limite de 5 s de cada um e o prazo por teste são os mesmos.
- Um `<system-reminder>` que não fecha fica na mensagem: pode ser a pessoa falando dele.

Limites conhecidos:
- A busca acha o começo das palavras, a partir de 3 letras: "autentica" encontra "autenticação", mas "enticação" não. Com 1 ou 2 letras, ou com número no fim, só a palavra inteira: "401" não encontra "4012".
- Mensagem com segredo num texto difícil some inteira, pela regra da #7, e só é achada por "oculto".
- Se a mensagem tem o caractere nulo (`\u0000`), o trecho da busca pode perder um pedaço. A conversa mostra tudo.
- A mesma mensagem copiada para outra sessão aparece só numa delas, a lida primeiro.
- "Voltar para o dia", na busca, leva a hoje, e não ao dia de onde a pessoa veio.

### Escolhas dos avisos (#16)
- "(falhou)" só aparece se nenhuma das ações do aviso deu certo. A hora é sempre a da última. Motivo: se uma tentativa funcionou, o arquivo foi lido ou apagado, e dizer "falhou" esconderia isso. Os detalhes mostram o resultado de cada ação. Fácil de desfazer: sim.
- "Instalou" conta pacotes, sem a versão. Numa edição do `pom.xml` ou do `build.gradle`, mostra o nome da dependência, como `org.mapstruct:mapstruct`. `MultiEdit` vale como `Edit`.
- `Write` que falhou não avisa: não dá para saber se ele criaria o arquivo.
- "Terminou com testes falhando" conta sessões e não leva "(falhou)", porque falhar já é o aviso.
- `. arquivo` é o mesmo comando que `source arquivo`, e avisa igual.
- `.env` numa pasta que depende de variável (`cat $DIR/.env`) avisa, porque o nome basta. Em apagar, caminho com variável nunca avisa.
- Apagar a própria pasta do projeto não é "fora". Apagar uma pasta acima dele é.
- Um `cd` que talvez não aconteça (dentro de `if` ou `for`, ou depois de `||`) deixa a pasta desconhecida: daí em diante, só caminho completo avisa.
- `git clean -n` e `git rm --cached` não avisam, embora contem como "apagou".
- Os avisos saem na ordem da tabela do SPEC, e não por hora.

Limites conhecidos:
- Não avisam: `cat < .env`, `cat .env*`, `rm` numa lista entre chaves com barra (`{a,../b}/x`), `find ... -exec rm`, `implementation 'a:b:1', 'c:d:1'` (só a primeira) e pacote instalado de um arquivo (`apt install ./x.deb`).
- `sudo -D pasta`, `env -C pasta` e `command cd pasta` não mudam a pasta seguida: o caminho relativo depois deles pode sair errado.
- Instalar com `--dry-run` avisa, como se tivesse instalado.
- Atalhos de pasta não são seguidos: `/tmp` e `/private/tmp`, no Mac, são pastas diferentes.
- De um comando só, contam os primeiros 5.000 comandos e 1.000 alvos. Caminho com mais de 1.024 letras não é seguido.

### Escolhas do MCP (#15)
- As ferramentas conferem os parâmetros, e não a biblioteca: a frase dela é em inglês. Parâmetro desconhecido é erro, porque um filtro com o nome errado, se fosse ignorado, daria uma resposta que parece certa.
- `projeto` recebe o nome, o caminho da pasta ou os dois como aparecem no trecho. Nome repetido é erro e pede o caminho. Alternativa: o número que a página usa, que ninguém conhece. Fácil de desfazer: sim.
- A marca `… [cortado]` conta dentro das 300, 500 ou 2.000 letras.
- Erro não leva o aviso de histórico: a frase é nossa, sem trecho de conversa.
- `resumo_do_dia` diz que há ações fora da contagem, mas não as lista: para isso há a página.
- Pedido de outro site e método errado em `/mcp` recebem a página de erro em HTML, como no resto do programa.

Limites conhecidos:
- O número do pedido (`id`) volta como veio, porque o protocolo exige: um `id` de milhares de letras faz a resposta passar das 20.000.
- Uma mensagem antiga pode imitar os cabeçalhos da resposta, como `Mensagem: x`. O aviso de histórico no começo vale para tudo.
- Projeto cujo nome com o caminho passa de 200 letras aparece cortado, e copiar esse valor em `projeto` não o acha.
- Pedido JSON-RPC com `params` no formato errado responde 500, com frase nossa: o código vem da biblioteca.

### Escolhas dos limites, das telas e do README (#19)
- Nada precisou mudar no programa para caber nos limites: com o volume da seção 8, 95% das respostas saíram em até 40 ms (página do dia) e 73 ms (busca e MCP), e 200 MB foram lidos em 12 s. As medidas usam o pior caso da busca: uma palavra que está nas 50.000 mensagens.
- O `./mvnw` fica em `app/`, ao lado do `pom.xml`, e os comandos do README são dados de lá. O README monta com `-DskipTests`: quem instala não precisa esperar os testes.
- O README liga ao Claude Code com `--scope user`, para valer em todos os projetos. Alternativa: só na pasta em que o comando é dado, o padrão do Claude Code. Fácil de desfazer: sim.
- Todos os exemplos de `entrada/` passaram para `/home/ana/...`, pela letra do SPEC. Bruno aparece no texto de uma conversa.
- O programa liga com `Enable-Native-Access` no manifesto: sem isso, o Java escrevia quatro linhas de aviso em inglês por causa do SQLite.

Limites conhecidos:
- O campo de data mostra o dia no formato do idioma do navegador, e não no da página: num navegador em inglês, `12/23/2026`.
- O roteiro da tela estreita e do teclado só roda onde há `navegador`: no GitHub, ele é pulado.
- No macOS, o README não foi seguido: os comandos são os mesmos, e o dono confirma na entrega.

### Pendências
- Disco cheio ou banco ocupado só aparece no log, e a página não avisa que os registros novos não entraram. Nenhum critério pedia; o programa tenta de novo a cada 30 segundos (#4).
- Numa pasta compartilhada, um `-wal` ou `-shm` deixado antes por outra pessoa só gera aviso no log. No lugar padrão, `~/.diario`, isso não acontece (#4).

### Visual novo, pedido pelo dono no PR 34
- O dono achou o visual antigo sem cuidado e escolheu o "Painel": calendário ao lado, um bloco por projeto, números grandes e tons escuros. É a estética da Apple, sem animação nem efeito.
- Só há o modo escuro, com a letra do próprio computador. Alternativa: um claro e um escuro, seguindo o sistema. Fácil de desfazer: sim, é só o estilo.
- O número grande sai da mesma contagem da frase, que continua inteira ao lado dele. O leitor de tela lê só a frase.
- O calendário marca os dias com ações, os mesmos dos botões "Dia anterior" e "Dia seguinte". As setas dele levam ao dia com ações mais próximo fora do mês. As páginas de erro não o têm: o erro pode ser do próprio banco.
- Em tela estreita, o calendário só aparece na página do dia.
