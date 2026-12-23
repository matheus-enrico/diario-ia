# 3: ler os registros e contar as ações por projeto

- O programa lê a pasta de registros ao iniciar e a cada 30 s, a partir da posição guardada, e `/` mostra o total de ações por projeto. `/saude` saiu.
- Cada lote grava ações, sessões e a nova posição na mesma transação. Há uma conexão para gravar e 5 que só leem.
- O `cwd` vale só de linhas `user` e `assistant`. No mesmo horário, vale a menor chave, para a ordem de leitura não importar.
- Os testes escrevem registros com `Linhas` e sobem a aplicação com `TesteDoDiario`, cada um com pasta e banco próprios.
- Nada voltou ao DEV. O QA acrescentou testes de borda, porque 11 de 35 estragos passavam despercebidos; ficaram 6, que não mudam nada para quem usa.
- Foi para a #4: o nome "Diário de IA" na página, `Content-Language` em português e `content` que não é texto nem lista. Para a #7: segredo em nome de arquivo no log e valor com aspas escapadas.
