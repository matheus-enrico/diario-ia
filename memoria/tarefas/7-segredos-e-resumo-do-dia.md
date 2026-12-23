# 7: esconder segredos e mostrar o resumo do dia

- `Mascara` acha as formas da 4.3 e troca por `[OCULTO]`. Com texto difícil (`TextoDificil`) ou dúvida de onde o segredo termina, o texto inteiro some. O que é aceito e o que fica de fora está em `docs/DECISOES.md`.
- `/` mostra o dia, `/detalhes` as ações de cada linha, e os botões pulam os dias vazios. Todo `Bash` ainda é "outro comando", até a #10.
- Efeito, resultado e chaves de comparação saem do texto cru; só o texto mascarado é guardado.
- Voltou 4 vezes e parou: cada conserto fechava o caso apontado, e a revisão achava outra combinação de aspas, YAML ou lista. O dono mandou simplificar.
- Depois disso, voltou mais 4 vezes: tempo ao quadrado e exceção; segredo depois do tipo (`token: string = "x"`) e `-u` de outro comando; e apóstrofo solto (`don't`) lido como aspa; e o teste de tempo, que no GitHub comparava textos com sobra de aspas diferente e era lento demais lá.
- O dono limitou o que reprova a comando de verdade, em forma escrita na 4.3.
- O que aprendemos: [[licoes/2026-12-na-duvida-esconder-tudo]].
