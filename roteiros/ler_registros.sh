#!/usr/bin/env bash
# Mostra cada projeto com o total de ações da IA, e o que entra nos registros aparece sozinho em até 40 segundos.

# Nomes novos a cada vez: o roteiro pode rodar de novo no mesmo banco.
marca="$(date +%s)-$$"
pasta="$ENTRADA_APP/roteiro-$marca"

acao() { # acao <sessão> <projeto> <código>
  printf '{"type":"assistant","uuid":"%s","sessionId":"%s-%s","cwd":"/home/ana/%s-%s","timestamp":"2026-12-23T14:30:06.000Z","isSidechain":false,"message":{"role":"assistant","content":[{"type":"tool_use","id":"%s-%s","name":"Bash","input":{"command":"ls"}}]}}\n' \
    "$3" "$1" "$marca" "$2" "$marca" "$3" "$marca"
}
# A página em uma linha só, sem as marcas do HTML: "loja-1 2 ações".
pagina() { curl -sf --noproxy '*' -m 5 "$URL_APP/" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }
espera() { # espera <texto>
  local limite=$((SECONDS + 40))
  until grep -qF -- "$1" <<< "$(pagina)"; do
    [ $SECONDS -lt $limite ] || { echo "Em 40 segundos não apareceu: $1. A página:"; pagina; return 1; }
    sleep 1
  done
}

pagina > /dev/null || { echo "A página não respondeu."; exit 1; }
espera " loja-api 6 ações "
espera " blog 2 ações "

mkdir -p "$pasta"
# Caminho principal junto dos erros mais comuns: linha quebrada, ação repetida e última linha sem quebra.
{ acao s1 loja a1; echo 'isto nao e json'; acao s1 loja a2; } > "$pasta/s1.jsonl"
acao s1 loja a5 | tr -d '\n' >> "$pasta/s1.jsonl"
{ acao s1 loja a1; acao s2 site a3; } > "$pasta/s2.jsonl"
espera " loja-$marca 2 ações "
espera " site-$marca 1 ação "

printf '\n' >> "$pasta/s1.jsonl"
acao s1 loja a4 >> "$pasta/s1.jsonl"
espera " loja-$marca 4 ações "
espera " site-$marca 1 ação "
