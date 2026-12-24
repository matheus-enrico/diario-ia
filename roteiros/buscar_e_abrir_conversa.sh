#!/usr/bin/env bash
# Busca nas conversas antigas, por palavras, projeto e período, e abre a conversa em volta de um resultado.

marca="m$(date +%s)$$"
registro="$ENTRADA_APP/busca-$marca.jsonl"
lugar=$(mktemp -d)
trap 'rm -rf "$lugar"' EXIT

fala() { # fala <minuto> <quem> <texto> [campo extra]
  printf '{"type":"%s","uuid":"%s-%s","sessionId":"%s","cwd":"/home/ana/busca-%s","timestamp":"2026-12-19T10:%s:00.000Z","isSidechain":false,%s"message":{"role":"%s","content":"%s"}}\n' \
    "$2" "$marca" "$1" "$marca" "$marca" "$1" "${4:-}" "$2" "$3" >> "$registro"
}
pede() { # pede <código esperado> <caminho> [campo=valor...]: a página fica em $lugar/pagina, e o texto dela em $lugar/texto
  local esperado=$1 caminho=$2 veio campo campos=()
  shift 2
  for campo in "$@"; do campos+=(--data-urlencode "$campo"); done
  veio=$(curl -s --noproxy '*' -m 5 -G ${campos[@]+"${campos[@]}"} -o "$lugar/pagina" -w '%{http_code}' "$URL_APP$caminho") || true
  [ "$veio" = "$esperado" ] || { echo "$caminho $*: esperava $esperado, veio $veio"; exit 1; }
  sed 's/<[^>]*>/ /g' "$lugar/pagina" | tr -s ' \n' ' ' > "$lugar/texto"
}
tem() { grep -qF -- "$1" "$lugar/texto" || { echo "Não achei: $1. A página:"; cat "$lugar/texto"; exit 1; }; }
nao_tem() { ! grep -qF -- "$1" "$lugar/texto" || { echo "Não devia haver: $1. A página:"; cat "$lugar/texto"; exit 1; }; }
clica() { # clica <texto do link, ou começo do endereço>
  local link
  link=$(tr '\n' ' ' < "$lugar/pagina" | sed 's/<a /\n<a /g' | grep -F -- "$1" | head -1 | sed -E 's/.*href="([^"#]*)[^"]*".*/\1/; s/&amp;/\&/g')
  [ -n "$link" ] || { echo "Não achei o link: $1"; exit 1; }
  pede 200 "$link"
}

for i in {10..40}; do fala "$i" "$([ $((i % 2)) = 0 ] && echo user || echo assistant)" "$marca Migração número n$i"; done
fala 41 user "$marca escondida" '"isMeta":true,'
fala 42 user "$marca a senha: Inventado7xyz"

limite=$((SECONDS + 40))
until pede 200 /busca "texto=$marca"; grep -qF ' 32 mensagens encontradas ' "$lugar/texto"; do
  [ $SECONDS -lt $limite ] || tem ' 32 mensagens encontradas '
  sleep 1
done
tem ' Página 1 de 2 '
clica 'Página seguinte'
tem ' Página 2 de 2 '
pede 404 /busca "texto=$marca" pagina=3
pede 200 /busca "texto=$marca escondida"
tem 'Tente menos palavras ou outro período'
pede 200 /busca "texto=$marca senha"
tem ' senha : [OCULTO] '
nao_tem 'Inventado7xyz'
pede 200 /busca "texto=$marca" de=2026-12-20
tem 'Nenhuma mensagem encontrada'
pede 200 /busca 'texto="*-:()'
tem 'Escreva pelo menos uma palavra'
pede 200 /busca "texto='; DROP TABLE mensagem; -- NEAR("
pede 400 /busca "texto=$marca" de=2026-12-23 ate=2026-12-22
tem 'vem antes da inicial'
pede 200 /busca texto=autenticacao
tem ' autenticação '
pede 200 /busca texto=autentica
tem ' autenticação '

pede 200 /busca "texto=n25 migracao $marca"
tem ' 1 mensagem encontrada '
tem ' 19 de dezembro de 2026, '
clica '/conversa?'
tem ' Mensagem escolhida '
tem "$marca Migração número n15 "
tem "$marca Migração número n35 "
nao_tem 'número n14 '
nao_tem 'número n36 '
clica 'Ver mais antes'
tem 'número n10 '
grep -qF 'Ver mais antes' "$lugar/texto" && { echo "O botão não sumiu no começo da conversa."; exit 1; }
clica 'Ver mais depois'
tem 'número n40 '
nao_tem 'Ver mais depois'
clica 'Voltar para a busca'
tem ' 1 mensagem encontrada '
pede 404 '/conversa?sessao=outra&mensagem=x'
tem 'Conversa não encontrada'
