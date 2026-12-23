# 10: classificar comandos, resultado dos testes e detalhes completos

- `service.comando` lê o texto do `Bash` uma vez só: `Separador` acha os comandos, `Grupo` e `Heredocs` pulam aspas, `$(...)` e heredoc, `Prefixos` tira `sudo` e companhia, e `Tabela` e `Sites` dizem o tipo. Comando novo na tabela é uma linha em `Tabela`.
- Os sites voltam como posições (`Faixa`) no comando cru, e `TextoSeguro.deServidores` aplica nelas as marcas de segredo do comando inteiro. Os caminhos dos avisos de apagar devem usar o mesmo jeito.
- `SaidaDeTestes` lê o resumo dos testes; a visão `linha_do_dia` só usa `resultado.testes` com `saida_escondida`.
- Os detalhes mostram os contados em `.item` e os outros em `.avulso`; `linha=fora` é `Linha` nula no serviço.
- Nos testes, `Linhas.acoes` usa `npm start`, que é "outro comando".
- Não houve revisão separada: um agente só fez tudo, por ordem do dono. O que ficou de fora está em `docs/DECISOES.md`.
- Seguiu a regra de [[licoes/2026-12-na-duvida-esconder-tudo]]: na dúvida, "outro comando", e provas por sorteio.
