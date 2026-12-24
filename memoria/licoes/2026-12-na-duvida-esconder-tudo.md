# Reconhecer texto livre: decidir a dúvida, e não entender tudo

- **Erro:** na #7, a troca de segredos voltou 7 vezes. Ela tentava entender aspas, YAML e listas, e sempre havia outra combinação.
- **Causa:** comando de terminal não tem fim de casos. Cada conserto supunha algo novo sobre o texto em volta: que toda aspa é do terminal, ou que o texto hostil repete um pedaço só.
- **Como evitar:**
  - Definir cedo o que fazer na dúvida (aqui, esconder o texto inteiro) e o que não reprova. Se faltar isso no SPEC, é pergunta para o dono já na segunda volta.
  - Dizer se há segredo só pelo que está colado nele, nunca pelo estado do texto anterior.
  - Provar com propriedades, e não com casos: cruzar pedaços curtos com prefixos e sufixos, e comparar o tempo em dois tamanhos. Ver `MascaraCombinacoesTests` e `MascaraAspasSoltasTests`.
- A #10 lê os mesmos comandos para classificar: vale a mesma regra.

Ver [[tarefas/7-segredos-e-resumo-do-dia]].
