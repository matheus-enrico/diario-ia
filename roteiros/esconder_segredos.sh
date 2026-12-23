#!/usr/bin/env bash
# Esconde senhas e chaves antes de guardar: na página, no lugar delas aparece [OCULTO].

marca="$(date +%s)-$$"
segredo="Inventado7$(date +%N)x"
pagina() { curl -sf --noproxy '*' -m 5 "$URL_APP/?dia=2026-12-22" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }
pagina > /dev/null || { echo "A página não respondeu."; exit 1; }

printf '{"type":"assistant","uuid":"u1","sessionId":"%s","cwd":"/home/ana/%s-token=%s","timestamp":"2026-12-22T14:30:06.000Z","isSidechain":false,"message":{"role":"assistant","content":[{"type":"tool_use","id":"toolu-%s","name":"Bash","input":{"command":"mysql --password %s"}}]}}\n' \
  "$marca" "$marca" "$segredo" "$marca" "$segredo" > "$ENTRADA_APP/segredo-$marca.jsonl"

limite=$((SECONDS + 40))
until grep -qF -- " $marca-token=[OCULTO] " <<< "$(pagina)"; do
  [ $SECONDS -lt $limite ] || { echo "Em 40 segundos o projeto não apareceu com [OCULTO]. A página:"; pagina; exit 1; }
  sleep 1
done
grep -qF ' painel ' <<< "$(pagina)" || { echo "Faltou o projeto painel:"; pagina; exit 1; }
! grep -qE "$segredo|inventada" <<< "$(pagina)" || { echo "Um segredo apareceu na página."; exit 1; }
html=$(curl -sf --noproxy '*' -m 5 "$URL_APP/?dia=2026-12-22" | tr '\n' ' ')
for projeto in "$marca-token=[OCULTO]" "painel"; do
  link=$(sed 's/<section /\n<section /g' <<< "$html" | grep -F "$projeto" | head -1 | sed -nE 's/.*href="(\/detalhes[^"]*)".*/\1/p' | sed 's/&amp;/\&/g')
  [ -n "$link" ] || { echo "Não achei o link de detalhes de $projeto."; exit 1; }
  detalhe=$(curl -sf --noproxy '*' -m 5 "$URL_APP$link" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' ')
  grep -qF '[OCULTO]' <<< "$detalhe" || { echo "Faltou [OCULTO] nos detalhes de $projeto: $detalhe"; exit 1; }
  ! grep -qE "$segredo|inventada" <<< "$detalhe" || { echo "Um segredo apareceu nos detalhes de $projeto."; exit 1; }
done
