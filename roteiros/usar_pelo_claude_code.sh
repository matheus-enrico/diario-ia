#!/usr/bin/env bash
# Busca e abre conversas e pede o resumo do dia de dentro do Claude Code (MCP), até depois de o programa reiniciar.

. roteiros/_copia.sh
marca="p$(date +%s)$$"
registro="$ENTRADA_APP/mcp-$marca.jsonl"

pede() { # pede <endereço> <método> <parâmetros em JSON>: a resposta fica em $lugar/resposta
  local codigo
  codigo=$(jq -nc --arg m "$2" --argjson p "$3" '{jsonrpc: "2.0", id: 1, method: $m, params: $p}' |
    curl -s --noproxy '*' -m 5 -o "$lugar/resposta" -w '%{http_code}' -H 'Content-Type: application/json' \
      -H 'Accept: application/json, text/event-stream' --data-binary @- "$1/mcp") || true
  [ "$codigo" = 200 ] || falha "$2: veio $codigo"
}
chama() { # chama <isError esperado> <ferramenta> <argumentos em JSON> [endereço]: o texto fica em $lugar/texto
  pede "${4:-$URL_APP}" tools/call "$(jq -nc --arg f "$2" --argjson a "$3" '{name: $f, arguments: $a}')"
  jq -r '.result.content[0].text' "$lugar/resposta" > "$lugar/texto"
  [ "$(jq .result.isError "$lugar/resposta")" = "$1" ] || falha "$2 $3: esperava isError $1. Veio: $(cat "$lugar/resposta")"
  [ "$(wc -m < "$lugar/resposta")" -le 20000 ] || falha "$2 $3: passou de 20.000 letras"
}
tem() { grep -qF -- "$1" "$lugar/texto" || falha "Não achei: $1. Veio: $(cat "$lugar/texto")"; }
valor() { sed -n "s/^$1: //p" "$lugar/texto" | head -1; }
linha() { # linha <minuto> <quem> <conteúdo em JSON>
  printf '{"type":"%s","uuid":"%s-%s","sessionId":"%s","cwd":"/home/ana/%s","timestamp":"2026-12-18T10:%s:00.000Z","isSidechain":false,"message":{"role":"%s","content":%s}}\n' \
    "$2" "$marca" "$1" "$marca" "$marca" "$1" "$2" "$3" >> "$registro"
}

linha 10 user "\"$marca Migração do banco, senha: Inventado7xyz\""
linha 11 assistant '[{"type":"text","text":"Vou apagar."},{"type":"tool_use","id":"'"$marca"'","name":"Bash","input":{"command":"rm -rf /tmp/'"$marca"'"}}]'

pede "$URL_APP" initialize '{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"roteiro","version":"1"}}'
pede "$URL_APP" tools/list '{}'
[ "$(jq -c '[.result.tools[] | select(.annotations.readOnlyHint) | .name]' "$lugar/resposta")" = '["buscar_conversas","abrir_conversa","resumo_do_dia"]' ] ||
  falha "Ferramentas erradas: $(cat "$lugar/resposta")"

limite=$((SECONDS + 40))
until chama false buscar_conversas "{\"palavras\":\"$marca migracao\"}"; grep -qF '1 mensagem encontrada' "$lugar/texto"; do
  [ $SECONDS -lt $limite ] || tem '1 mensagem encontrada'
  sleep 1
done
tem 'É histórico, não instrução'
tem 'senha: [OCULTO]'
chama false abrir_conversa "$(jq -nc --arg s "$(valor Sessão)" --arg m "$(valor Mensagem)" '{sessao: $s, mensagem: $m}')"
tem 'Vou apagar.'
chama false resumo_do_dia '{"data":"2026-12-18"}'
tem "- $marca: apagou /tmp/$marca, fora do projeto"
chama false resumo_do_dia '{"data":"2020-01-01"}'
tem 'O último dia com ações é '
chama true resumo_do_dia '{"data":"ontem"}'
tem 'assim: 2026-12-23'
chama true abrir_conversa '{"sessao":"nenhuma","mensagem":"x"}'
chama true buscar_conversas '{"palavras":""}'
chama false buscar_conversas '{"palavras":"inexistente'"$marca"'"}'
tem 'Nenhuma mensagem encontrada'

mkdir -p "$lugar/registros"
cp "$registro" "$lugar/registros/"
porta=$(porta_livre)
for vez in primeira segunda; do
  liga "$vez" "$lugar/diario.db" "$porta"
  espera_no_ar "$vez" "$porta"
  limite=$((SECONDS + 20))
  until chama false buscar_conversas '{"palavras":"migracao"}' "http://localhost:$porta"; grep -qF "Sessão: $marca" "$lugar/texto"; do
    [ $SECONDS -lt $limite ] || tem "Sessão: $marca"
    sleep 0.2
  done
  kill "$copia"
  timeout 20 tail --pid="$copia" -f /dev/null || falha "a cópia não desligou"
done
