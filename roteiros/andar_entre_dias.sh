#!/usr/bin/env bash
# Vai de um dia a outro pela página, pulando os vazios, e um dia sem nada diz isso e oferece o último que tem.

marca="$(date +%s)-$$"
# Dias bem antigos, para nenhum outro registro ficar entre eles nem antes deles.
for data in 2019-03-01 2019-03-10; do
  printf '{"type":"assistant","uuid":"u","sessionId":"%s","cwd":"/home/ana/dias-%s","timestamp":"%sT12:00:00.000Z","isSidechain":false,"message":{"role":"assistant","content":[{"type":"tool_use","id":"%s-%s","name":"Bash","input":{"command":"ls"}}]}}\n' \
    "$marca" "$marca" "$data" "$data" "$marca"
done > "$ENTRADA_APP/dias-$marca.jsonl"

pagina() { curl -sf --noproxy '*' -m 5 "$URL_APP$1" | tr -s ' \n' ' '; }
botao() { sed -nE "s/.*href=\"([^\"]*)\">$2<.*/\1/p" <<< "$(pagina "$1")"; } # botao <página> <texto>: para onde ele leva
confere() { [ "$2" = "$3" ] || { echo "$1: esperava \"$3\", veio \"$2\""; exit 1; }; }
tem() { grep -qF -- "$2" <<< "$(pagina "$1")" || { echo "$1: não achei \"$2\". Veio:"; pagina "$1"; exit 1; }; }

pagina / > /dev/null || { echo "A página não respondeu."; exit 1; }
limite=$((SECONDS + 40))
until grep -qF "dias-$marca" <<< "$(pagina '/?dia=2019-03-10')"; do
  [ $SECONDS -lt $limite ] || { echo "Em 40 segundos os registros não apareceram."; exit 1; }
  sleep 1
done

confere 'no primeiro dia, anterior' "$(botao '/?dia=2019-03-01' 'Dia anterior')" ''
confere 'no primeiro dia, seguinte' "$(botao '/?dia=2019-03-01' 'Dia seguinte')" '/?dia=2019-03-10'
confere 'no dia vazio, anterior' "$(botao '/?dia=2019-03-05' 'Dia anterior')" '/?dia=2019-03-01'
confere 'no dia vazio, seguinte' "$(botao '/?dia=2019-03-05' 'Dia seguinte')" '/?dia=2019-03-10'
tem '/?dia=2019-03-05' 'Nenhuma ação neste dia.'
tem '/?dia=2019-03-05' 'Ver o último dia com ações: '
tem '/?dia=2019-03-05' '<input type="date" id="dia" name="dia"'
confere 'depois do último dia, seguinte' "$(botao '/?dia=2090-01-01' 'Dia seguinte')" ''
tem '/?dia=2026-12-18' 'Neste dia, a IA só leu arquivos.'
