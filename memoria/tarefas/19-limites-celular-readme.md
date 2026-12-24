# 19: limites, celular e teclado, e README

- `desempenho.json` mede a página do dia, a busca e o MCP. `roteiros/_volume.sh` inventa os dados da seção 8 na primeira medida e espera a leitura; as outras duas reaproveitam.
- `roteiros/primeira_leitura.sh` sobe uma cópia com `-Xmx512m`, lê 200 MB mais uma linha de 300 MB e pede as páginas durante a leitura.
- `AcessibilidadeTests` percorre todas as rotas, inclusive as de erro. Rota nova entra em `todasAsPaginas()`. Ele também calcula o contraste de toda cor de texto sobre todo fundo de `estilo.css`: use cor em hexadecimal.
- `roteiros/tela_estreita_e_teclado.sh` usa `navegador run-code` para medir a largura em 390 pixels e apertar Tab em cada página.
- `ReadmeTests` compara o README com o programa; `ExemplosTests` confere `entrada/`. Mudou porta, variável, comando, ferramenta ou exemplo: mudam juntos.
- Num roteiro, `curl | grep -q` falha com `pipefail` quando a página é grande: use `grep -q ... <<< "$(curl ...)"`.
- Um agente só fez tudo, por ordem do dono. Escolhas e limites estão em `docs/DECISOES.md`.
