# Glossário

As palavras do negócio, cada uma com um sentido só. Quem escreve é o SPEC, conversando com o dono.
Use estes nomes no código, nos testes, nas issues e nos PRs.

<!-- - **Pedido**: o que o cliente confirmou e vai pagar. Não usar: compra, ordem. -->

- **Registro**: arquivo `.jsonl` que o Claude Code grava. Não usar: log, transcrição.
- **Ação**: uma coisa que a IA fez, com tipo, detalhe e resultado. Não usar: evento, tarefa.
- **Mensagem**: texto escrito pela pessoa ou resposta em texto da IA.
- **Sessão**: uma conversa do Claude Code, do começo ao fim, mesmo que retomada.
- **Projeto**: a pasta em que a sessão começou.
- **Resumo**: as até 5 linhas de um projeto num dia.
- **Aviso**: item de "Merece atenção". Não usar: alerta, erro.
- **Detalhes**: a lista de ações por trás de uma linha do resumo.
- **Rodada**: cada leitura dos registros, a cada 30 segundos.
