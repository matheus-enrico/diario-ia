# 15: usar o diário de dentro do Claude Code (MCP)

- Cada ferramenta é uma `Ferramenta` em `controller.mcp`, sobre os serviços das páginas. `ServidorMcp` as anuncia, com `readOnlyHint` e o aviso de histórico. Ferramenta nova: uma classe com `@Order`, e entra nas provas de `RespostaMcpTests`.
- Só `RespostaMcp` monta resposta: `partes` divide o espaço entre textos, `linhas` corta por linha inteira. Tudo é medido já em JSON.
- Pedido que a pessoa pode corrigir é `PedidoErrado`, com frase nossa. `Argumentos` recusa parâmetro desconhecido.
- `config.McpConfig` troca os erros da biblioteca por frases nossas, nos dois `JsonMapper`, e desliga a conferência de parâmetros dela.
- O 405 de `/mcp` sai de `FiltroDeEndereco`, como manda [[licoes/2026-12-tomcat-responde-antes-do-filtro]].
- Nos testes, `TesteDoDiario.mcp(...)` chama uma ferramenta pela rede, `saidasDoMcp()` junta tudo o que o MCP mostra e `ProgramaAvulso` sobe o programa em outro processo.
- Não houve revisão separada: um agente só fez tudo, por ordem do dono. Escolhas e limites estão em `docs/DECISOES.md`.
