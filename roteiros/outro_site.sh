#!/usr/bin/env bash
# Recusa o pedido que vem de outro site, protege toda resposta e mostra páginas de erro próprias.

lugar=$(mktemp -d)
trap 'rm -rf "$lugar"' EXIT
porta=${URL_APP##*:}

pede() { # pede <código esperado> <texto esperado na resposta, ou vazio> <caminho> [opções do curl...]
  local codigo=$1 texto=$2 caminho=$3 veio
  shift 3
  veio=$(curl -s --noproxy '*' -m 5 -D "$lugar/topo" -o "$lugar/corpo" -w '%{http_code}' "$@" "$URL_APP$caminho") || true
  [ "$veio" = "$codigo" ] || { echo "$caminho $*: esperava $codigo, veio $veio"; exit 1; }
  [ -z "$texto" ] || grep -qF -- "$texto" "$lugar/corpo" || { echo "$caminho $*: não achei \"$texto\". Veio:"; cat "$lugar/corpo"; exit 1; }
  for cabecalho in "Content-Security-Policy: default-src 'none'" 'X-Content-Type-Options: nosniff' \
    'Referrer-Policy: no-referrer' 'X-Frame-Options: DENY'; do
    grep -qiF -- "$cabecalho" "$lugar/topo" || { echo "$caminho $*: faltou $cabecalho"; exit 1; }
  done
  ! grep -qi '^access-control-' "$lugar/topo" || { echo "$caminho $*: a resposta libera outro site"; exit 1; }
}

pede 200 '<h1>Diário de IA</h1>' /
pede 200 'main' /estilo.css
for endereco in "localhost:$porta" "127.0.0.1:$porta" "[::1]:$porta"; do
  pede 200 'Diário de IA' / -H "Host: $endereco" -H "Origin: http://$endereco"
done
for caminho in / /nao-existe /estilo.css /error; do
  pede 403 'Pedido recusado' "$caminho" -H 'Host: mau.exemplo'
  pede 403 'Pedido recusado' "$caminho" -H "Host: localhost.mau.exemplo:$porta"
  pede 403 'Pedido recusado' "$caminho" -H 'Origin: http://mau.exemplo'
  pede 403 'Pedido recusado' "$caminho" -H 'Origin: null'
done
pede 403 'Pedido recusado' / -X TRACE -H 'Host: mau.exemplo'
pede 405 'Pedido não aceito' / -X TRACE
pede 400 '' / -H 'Host:'
pede 200 '' / -X OPTIONS --request-target '*'
pede 403 '' / -X OPTIONS --request-target '*' -H 'Host: mau.exemplo'
pede 404 'Página não encontrada' /nao-existe
pede 405 'Pedido não aceito' / -X POST
for caminho in /mcp /%6dcp; do
  pede 403 'Pedido recusado' "$caminho" -X POST -H 'Host: mau.exemplo'
  pede 403 'Pedido recusado' "$caminho" -X POST -H 'Origin: http://mau.exemplo'
  pede 405 '' "$caminho"
  pede 405 '' "$caminho" -X OPTIONS -H "Origin: $URL_APP" -H 'Access-Control-Request-Method: POST'
done
pede 400 '"error"' /mcp -X POST -H 'Content-Type: application/json' -H 'Accept: application/json, text/event-stream' -d '{'
