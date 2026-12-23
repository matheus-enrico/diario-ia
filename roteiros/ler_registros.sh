#!/usr/bin/env bash
# Mostra o que a IA fez em cada projeto, e o que entra nos registros aparece sozinho em até 40 segundos.

# Nomes novos a cada vez: o roteiro pode rodar de novo no mesmo banco.
marca="$(date +%s)-$$"
pasta="$ENTRADA_APP/roteiro-$marca"

acao() { # acao <sessão> <projeto> <código>
  printf '{"type":"assistant","uuid":"%s","sessionId":"%s-%s","cwd":"/home/ana/%s-%s","timestamp":"2026-12-23T14:30:06.000Z","isSidechain":false,"message":{"role":"assistant","content":[{"type":"tool_use","id":"%s-%s","name":"Bash","input":{"command":"ls"}}]}}\n' \
    "$3" "$1" "$marca" "$2" "$marca" "$3" "$marca"
}
# A página do dia em uma linha só, sem as marcas do HTML: "loja-1 Rodou 2 outros comandos".
dia=2026-12-23
pagina() { curl -sf --noproxy '*' -m 5 "$URL_APP/?dia=$dia" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }
espera() { # espera <texto>
  local limite=$((SECONDS + 40))
  until grep -qF -- "$1" <<< "$(pagina)"; do
    [ $SECONDS -lt $limite ] || { echo "Em 40 segundos não apareceu: $1. A página:"; pagina; return 1; }
    sleep 1
  done
}

pagina > /dev/null || { echo "A página não respondeu."; exit 1; }
espera " blog Acessou o site spring.io Rodou 1 outro comando "
dia=2026-12-21 espera " loja-api Criou 1 arquivo Rodou os testes 1 vez: falhou Rodou 1 outro comando "
dia=2026-12-22 espera " loja-api Alterou 1 arquivo Acessou o site docs.spring.io "

mkdir -p "$pasta"
# Caminho principal junto dos erros mais comuns: linha quebrada, ação repetida e última linha sem quebra.
{ acao s1 loja a1; echo 'isto nao e json'; acao s1 loja a2; } > "$pasta/s1.jsonl"
acao s1 loja a5 | tr -d '\n' >> "$pasta/s1.jsonl"
{ acao s1 loja a1; acao s2 site a3; } > "$pasta/s2.jsonl"
espera " loja-$marca Rodou 2 outros comandos "
espera " site-$marca Rodou 1 outro comando "

printf '\n' >> "$pasta/s1.jsonl"
acao s1 loja a4 >> "$pasta/s1.jsonl"
espera " loja-$marca Rodou 4 outros comandos "
espera " site-$marca Rodou 1 outro comando "
