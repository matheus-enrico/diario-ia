# 16: "Merece atenção", com os quatro avisos

- `service.comando.Suspeitos` acha o que pode virar aviso: `Pastas` segue os `cd`, `Expansao` resolve aspas, `~` e variáveis, e `Apagados`, `Leituras` e `Pacotes` leem cada comando. `model.Dependencias` lê o `pom.xml` e o `build.gradle`.
- `Letras` e `TextoMontado` guardam de onde veio cada letra de um caminho. É assim que o que o comando esconde some também do alvo.
- O banco guarda a suspeita, e a visão `aviso_do_dia` decide se ela vira aviso, com o projeto e o resultado de agora. Resumo e detalhes leem dela.
- Aviso novo: valor em `Aviso`, frase em `FrasesDeAvisos` e parte na visão. O MCP deve usar `Dia.avisos()`, que já traz o texto pronto.
- Nos testes, `PaginaLida.avisos()` lê as linhas, e `Linhas.edicao` e `Linhas.gravacao` escrevem `Edit` e `Write`.
- Voltou uma vez: num dia com 180 mil ações, a consulta dos avisos passava de 20 s, porque o SQLite procurava o "teste seguinte" em toda ação. Quem pegou foi `roteiros/desligar_a_forca.sh`. Mudou a visão? Olhe o `EXPLAIN QUERY PLAN`.
- Não houve revisão separada: um agente só fez tudo, por ordem do dono. Escolhas e limites estão em `docs/DECISOES.md`.
- Segue [[licoes/2026-12-na-duvida-esconder-tudo]]: na dúvida, não avisa.
