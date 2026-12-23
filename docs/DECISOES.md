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

### O que se exige da troca por `[OCULTO]` (#7)
Dúvida: a seção 4.3 lista formas, mas um comando de terminal pode escrever cada uma de infinitos jeitos. Escolha: tem de esconder toda forma da 4.3 como uma pessoa ou a IA a escreveria: solta, entre aspas simples ou duplas, com aspas escapadas dentro de outro comando, em JSON, YAML e lista, no começo, no meio e no fim do texto. Na dúvida, esconde a mais. Não é exigido entender tudo o que o terminal entende: valor montado por variável, por texto colado de pedaços (`"a"'b'\c`) ou por outro programa pode sobrar em parte. Motivo: o SPEC (4.9) já diz que a troca reconhece formas conhecidas e não garante tudo; o README vai repetir. Vazamento de forma listada continua sendo erro. Fácil de desfazer: só para registros ainda não lidos.
- Exigido, cada forma da 4.3 combinada com: solta; entre `'...'` ou `"..."`; dentro de `sh -c '...'` ou `sh -c "..."`, com as aspas de dentro escapadas (`\"` e `'\''`); JSON numa linha ou em várias; YAML com `chave: valor`, lista de itens ou bloco `|` e `>`, com a chave com ou sem aspas; lista em `[ ]`, `( )` ou `{ }`; no começo, no meio e no fim do texto. A repetição de valor comprido e o comando seguinte valem em todas.
- Limite aceito, vai como sugestão: etiqueta e âncora de YAML (`!!str`, `&nome`); endereço com espaço na senha; `'abc\' x'` de outras linguagens; e o que os dois itens abaixo dizem.
- Esconde a mais, de propósito: o resto do texto entre aspas em `"token=x&nome=ana"`, o bloco recuado depois de `senha:` e parte de um endereço com `:` e `@`, como `http://servidor:8080/a@b`.
- Limite aceito: segredo com espaço e sem aspas próprias só some até o espaço, como em `echo "roda --password=a b"`. Esconder até o fim engoliria o comando seguinte, que a issue manda deixar à vista. O nome e o valor em campos separados (`{"name": "TOKEN", "value": "x"}`) também não são reconhecidos.

### O esquema inicial do banco muda no próprio `001.sql` até a primeira entrega (#7)
Dúvida: criar uma migração para as colunas e tabelas novas, ou mudar o esquema inicial. Escolha: mudar o inicial. Motivo: nenhuma versão foi entregue, então não há banco de ninguém para converter. Depois da entrega, toda mudança tem de migrar. Fácil de desfazer: sim.

### Escolhas menores da #7
- Site conta mesmo se o acesso falhou: o SPEC só exige sucesso para arquivos.
- A linha do último tipo diz "Rodou 3 outros comandos".
- Dia só com ações recusadas ou alterações que falharam diz "Nada deste dia entrou no resumo" e continua na navegação.
- Comando desconhecido colado depois de um segredo sem aspas (`SENHA=abc;meu-script x`) é escondido junto: pode ser parte do segredo.

### Pendências
- **#7 parada**, depois de 4 voltas ao DEV. O resumo do dia, os detalhes e a navegação não tiveram reprovação na última revisão de REVIEW e SEC; o que reprova é a troca de segredos. Faltam quatro erros, com teste em `SecFalhasTests` e `RevisaoDaMascaraTests`: `pwd` repetido trava a leitura (tempo quadrático em `Nomes.guardaOsDeDentro`); bloco YAML entre aspas numa linha recuada vaza; item de lista com `&` ou `;`, entre aspas, vaza na repetição; e `\"` no meio do valor, dentro de `sh -c "..."`, engole o comando seguinte. O dono precisa decidir como seguir: liberar mais uma volta, só com esses quatro; ou simplificar a troca, para esconder o texto inteiro da ação quando houver nome sensível em combinação difícil. #10, #13, #15, #16 e #19 dependem dela.
- Disco cheio ou banco ocupado só aparece no log, e a página não avisa que os registros novos não entraram. Nenhum critério pedia; o programa tenta de novo a cada 30 segundos (#4).
- Numa pasta compartilhada, um `-wal` ou `-shm` deixado antes por outra pessoa só gera aviso no log. No lugar padrão, `~/.diario`, isso não acontece (#4).
