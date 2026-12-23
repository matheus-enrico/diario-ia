# 4: iniciar com segurança, recusar outros sites e continuar lendo

- `FiltroDeEndereco` recusa `Host` e `Origin` de outro site e põe os cabeçalhos em toda resposta. É uma válvula do Tomcat, e não um filtro: ver [[licoes/2026-12-tomcat-responde-antes-do-filtro]].
- `ErroController` faz a página de todo erro, em qualquer método e `Accept`. É um componente de nome `/error`, porque o Semgrep barra `@RequestMapping` sem método.
- `ArquivoDoBanco` cuida da trava e das permissões; `AnaliseDeInicio` põe em uma frase o que impede de ligar. No log, só o nosso código fala.
- A leitura pula linha estragada, com mais de 20 MB ou recusada pelo banco. Se a gravação falha, a posição não anda. `Situacao` conta à página o andamento.
- Roteiros que sobem uma cópia própria usam `roteiros/_copia.sh`.
- Voltou 3 vezes ao DEV: banco sem escrita subia calado, e `TRACE` de outro site recebia 405; a varredura barrou a rota de erro; a trava ficava aberta quando criar o banco falhava.
