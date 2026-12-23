# O Tomcat responde a alguns pedidos antes de qualquer filtro

- **Erro:** `TRACE` com `Host` de outro site recebeu 405 em vez de 403, e `OPTIONS *` saiu com 200 e sem os cabeçalhos de proteção.
- **Causa:** o Tomcat responde sozinho a `TRACE`, `OPTIONS *` e pedido malfeito. O filtro só via o despacho de erro, que deixava passar.
- **Como evitar:** regra que vale para toda resposta fica na válvula `FiltroDeEndereco`. Rota ou servidor novo, como `/mcp`, entra em `ProtecaoTests`, que usa servidor de verdade: `MockMvc` não mostra esses casos.

Ver [[tarefas/4-iniciar-com-seguranca]].
