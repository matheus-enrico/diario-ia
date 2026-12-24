# 13: buscar nas conversas e abrir a conversa em volta

- `TradutorDeFalas` decide o que é mensagem, com as exclusões da seção 4.7 do SPEC. `mensagem` guarda o texto já sem segredo, e um gatilho o põe no índice `mensagem_busca`.
- `BuscaService` e `ConversaService` não conhecem HTTP: o MCP deve usar os dois. `Consulta` põe cada palavra entre aspas; `Trecho` separa os destaques com marcas sorteadas.
- `BuscaPedido` monta todo endereço que leva a busca junto. Endereço com texto digitado sai dele, e não de `@{...}`.
- O esquema agora vai inteiro ao SQLite (`BancoConfig`): o separador do Spring cortava o gatilho no primeiro `;`.
- Nos testes, `TesteDoDiario.busca(...)` lê a página da busca, e `Linhas.mensagem` escreve uma fala. Tabela nova entra na limpeza de `comecaVazio`.
- Não houve revisão separada: um agente só fez tudo, por ordem do dono. Escolhas e limites estão em `docs/DECISOES.md`.
- Segue [[tarefas/7-segredos-e-resumo-do-dia]] para esconder segredo.
