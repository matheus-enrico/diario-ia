#!/usr/bin/env bash
# Desligar à força no meio da leitura não estraga o banco, não perde nem repete ação.

curl -sf --noproxy '*' -m 5 -o /dev/null "$URL_APP/" || { echo "A página não respondeu."; exit 1; }
source roteiros/_copia.sh

arquivos=60 por_arquivo=3000
total=$((arquivos * por_arquivo))
mkdir "$lugar/registros"
# Cada arquivo começa repetindo a última ação do anterior, como numa sessão retomada.
python3 -I - "$lugar/registros" $arquivos $por_arquivo <<'PY'
import json, sys
pasta, arquivos, por_arquivo = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
def acao(n):
    return json.dumps({"type": "assistant", "uuid": f"u{n}", "sessionId": f"s{n // por_arquivo}", "cwd": "/home/ana/loja-api",
        "timestamp": "2026-12-23T14:30:00.000Z", "isSidechain": False, "message": {"role": "assistant",
        "content": [{"type": "tool_use", "id": f"toolu_{n}", "name": "Bash", "input": {"command": "npm start"}}]}}) + "\n"
for a in range(arquivos):
    with open(f"{pasta}/s{a}.jsonl", "w") as f:
        f.writelines(acao(n) for n in range(max(0, a * por_arquivo - 1), (a + 1) * por_arquivo))
PY

banco=$lugar/diario.db
acoes_em() { grep -oE 'Rodou [0-9]+ outros? comandos?' <<< "$(pagina_da "$1")" | grep -oE '[0-9]+' || echo 0; }

guardadas=0
for vez in 1 2 3 4; do
  porta=$(porta_livre)
  liga "vez-$vez" "$banco" "$porta"
  espera_no_ar "vez-$vez" "$porta"
  limite=$((SECONDS + 20))
  # Espera a leitura andar desde a última queda e mata sem avisar.
  until agora=$(acoes_em "$porta"); [ "$agora" -gt "$guardadas" ]; do
    [ $SECONDS -lt $limite ] || falha "A leitura não andou depois da queda $((vez - 1)): $agora ações."
  done
  kill -9 "$copia"
  wait "$copia" 2> /dev/null || true
  [ "$agora" -lt $total ] || falha "A leitura acabou antes da queda $vez: o roteiro não provou nada."
  guardadas=$agora
done

porta=$(porta_livre)
liga ultima "$banco" "$porta"
espera_no_ar ultima "$porta"
limite=$((SECONDS + 40))
while grep -qE 'Lendo|Procurando' <<< "$(pagina_da "$porta")"; do
  [ $SECONDS -lt $limite ] || falha "A leitura não terminou: $(pagina_da "$porta")"
  sleep 0.2
done
[ "$(acoes_em "$porta")" = $total ] || falha "Esperava $total ações, a página mostra $(acoes_em "$porta")."
integro "$banco"
echo "Quedas com a leitura pela metade: 4. A última, em $guardadas de $total."
