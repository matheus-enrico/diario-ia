#!/usr/bin/env bash
# Resume o dia de cada projeto, e cada linha abre as ações por trás dela, com hora, comando ou caminho e resultado.

marca="$(date +%s)-$$"
registro="$ENTRADA_APP/resumo-$marca.jsonl"
lugar=$(mktemp -d)
trap 'rm -rf "$lugar"' EXIT

linha() { # linha <hora> <quem> <conteúdo> [campo extra]
  printf '{"type":"%s","uuid":"u","sessionId":"%s","cwd":"/home/ana/resumo-%s","timestamp":"2026-12-20T%s:00.000Z","isSidechain":false,%s"message":{"role":"%s","content":[%s]}}\n' \
    "$2" "$marca" "$marca" "$1" "${4:-}" "$2" "$3" >> "$registro"
}
uso() { linha "$1" assistant "{\"type\":\"tool_use\",\"id\":\"$2-$marca\",\"name\":\"$3\",\"input\":{\"$4\":\"$5\"}}"; }
retorno() { linha "$1" user "{\"type\":\"tool_result\",\"tool_use_id\":\"$2-$marca\",\"content\":\"$3\"$4}" "${5:-}"; }

pede() { # pede <código esperado> <caminho>: a página fica em $lugar/pagina, e o texto dela em $lugar/texto
  local veio
  veio=$(curl -s --noproxy '*' -m 5 -o "$lugar/pagina" -w '%{http_code}' "$URL_APP$2") || true
  [ "$veio" = "$1" ] || { echo "$2: esperava $1, veio $veio"; exit 1; }
  sed 's/<[^>]*>/ /g' "$lugar/pagina" | tr -s ' \n' ' ' > "$lugar/texto"
}
tem() { grep -qF -- "$1" "$lugar/texto" || { echo "Não achei: $1. A página:"; cat "$lugar/texto"; exit 1; }; }
espera() { # espera <texto> na página do dia, recarregando
  local limite=$((SECONDS + 40))
  until pede 200 '/?dia=2026-12-20'; grep -qF -- "$1" "$lugar/texto"; do
    [ $SECONDS -lt $limite ] || tem "$1"
    sleep 1
  done
}
abre() { # abre <frase>: segue o link da linha, como quem clica
  local link
  link=$(tr -d '\n' < "$lugar/pagina" | grep -oE "<a [^>]*>$1</a>" | tail -1 | sed -E 's/.*href="([^"]*)".*/\1/; s/&amp;/\&/g')
  [ -n "$link" ] || { echo "Não achei o link: $1"; exit 1; }
  pede 200 "$link"
}

uso 10:00 a1 Write file_path /x/novo.txt
retorno 10:00 a1 ok '' '"toolUseResult":{"type":"create"},'
uso 10:05 a2 Edit file_path /x/novo.txt
retorno 10:05 a2 ok ''
uso 10:10 a3 Edit file_path /x/falhou.txt
retorno 10:10 a3 erro ',"is_error":true'
uso 10:15 a4 Bash command 'npm start'
retorno 10:15 a4 'Exit code 1' ',"is_error":true'
uso 10:20 a5 Bash command 'git push --force'
retorno 10:20 a5 "The user doesn't want to proceed with this tool use." ',"is_error":true'
uso 10:22 a8 Bash command 'cd app && mvn test | tail'
retorno 10:22 a8 '[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0' ''
uso 10:23 a9 Bash command 'echo \"rm -rf x\"; rm -rf build && npm install'
retorno 10:23 a9 ok ''
uso 10:25 a6 WebFetch url 'https://Exemplo.com/caminho?chave=1'

espera " resumo-$marca Criou 1 arquivo Rodou os testes 1 vez: passou Apagou 1 vez Instalou 1 vez E mais: acessou 1 site , rodou 1 outro comando Fora da contagem "
! grep -qiE 'http-equiv|<script' "$lugar/pagina" || { echo "A página se recarrega sozinha."; exit 1; }
abre 'rodou 1 outro comando'
tem ' 1 ação '
tem ' outro comando npm start falha '
pede 200 '/?dia=2026-12-20'
abre 'Criou 1 arquivo'
tem ' 1 arquivo /x/novo.txt '
grep -qE ' criou sucesso [0-9:]+ alterou sucesso ' "$lugar/texto" || { echo "Faltou uma ação no arquivo:"; cat "$lugar/texto"; exit 1; }

uso 10:30 a7 Bash command 'npm run lint'
espera " resumo-$marca Criou 1 arquivo Rodou os testes 1 vez: passou Apagou 1 vez Instalou 1 vez E mais: acessou 1 site , rodou 2 outros comandos Fora da contagem "
abre 'rodou 2 outros comandos'
tem ' outro comando npm run lint desconhecido '

pede 200 '/?dia=2026-12-20'
abre 'Rodou os testes 1 vez: passou'
tem ' rodou testes cd app &amp;&amp; mvn test | tail sucesso '
pede 200 '/?dia=2026-12-20'
abre 'Fora da contagem'
tem ' Não executadas 10:20 outro comando git push --force não executada '
tem ' Sem sucesso 10:10 alterou /x/falhou.txt falha '

# Mais de 100 ações, em páginas, e um comando longo, que abre inteiro na própria página.
longo=$(printf 'x%.0s' {1..400})
uso 10:40 longo Bash command "echo $longo"
for i in {100..200}; do uso 10:41 "p$i" Bash command "ls $i"; done
espera 'rodou 104 outros comandos'
abre 'rodou 104 outros comandos'
tem ' 104 ações '
tem ' Página 1 de 2 '
tem " echo $longo "
grep -qE '<summary><code[^>]*>echo x{295}…</code>' "$lugar/pagina" || { echo "O comando longo não apareceu cortado."; exit 1; }
abre 'Página seguinte'
tem ' ls 200 desconhecido '
pede 404 "$(grep -oE 'href="[^"]*pagina=1"' "$lugar/pagina" | sed -E 's/href="(.*)1"/\13/; s/&amp;/\&/g')"

pede 400 '/?dia=2026-02-30'
tem 'ano, mês e dia'
pede 400 '/?dia=ontem'
pede 404 '/detalhes?dia=2026-12-20&projeto=999999&linha=outros'
tem 'Projeto não encontrado'
pede 404 '/detalhes?dia=2026-12-20&projeto=1&linha=inventada'
