#!/usr/bin/env bash
# Lê 200 MB de registros pela primeira vez em até 60 segundos, com 512 MB de memória, e as páginas respondem enquanto isso.

curl -sf --noproxy '*' -m 5 -o /dev/null "$URL_APP/" || { echo "A página não respondeu."; exit 1; }
source roteiros/_copia.sh

mkdir "$lugar/registros"
# Metade do volume é conteúdo de arquivo e saída de comando, como nos registros de verdade; o resto são ações e conversa.
acoes=$(python3 -I - "$lugar/registros" <<'PY'
import json, random, sys
sorteio, pasta, n, total = random.Random(19), sys.argv[1], 0, 0
palavras = "o login falha com erro depois de renovar token banco página migração teste arquivo pedido cliente".split()
textos = [" ".join(sorteio.choices(palavras, k=300)) for _ in range(200)]
def linha(tipo, codigo, sessao, conteudo):
    return json.dumps({"type": tipo, "uuid": codigo, "sessionId": sessao, "cwd": "/home/ana/loja-api", "timestamp": "2026-12-23T14:30:00.000Z",
                       "isSidechain": False, "message": {"role": tipo, "content": conteudo}}, ensure_ascii=False) + "\n"
while total < 200_000_000:
    sessao = f"s{n}"
    with open(f"{pasta}/{sessao}.jsonl", "w", encoding="utf-8") as arquivo:
        for _ in range(250):
            comando = f"git log -{n} && grep -rn 'renovar token' src | sort | head -{n % 90}" + (f" && cat > nota-{n}.txt <<'FIM'\n{textos[n % 200]}\nFIM" if n % 5 == 0 else "")
            for pronta in (linha("user", f"p{n}", sessao, textos[n % 200][:400]),
                           linha("assistant", f"a{n}", sessao, [{"type": "text", "text": textos[-n % 200][:600]},
                                 {"type": "tool_use", "id": f"toolu_{n}", "name": "Bash", "input": {"command": comando}}]),
                           linha("user", f"r{n}", sessao, [{"type": "tool_result", "tool_use_id": f"toolu_{n}", "content": textos[n % 200]}])):
                total += arquivo.write(pronta)
            n += 1
# E uma linha que não caberia na memória: é pulada sem atrapalhar as outras.
with open(f"{pasta}/enorme.jsonl", "w") as arquivo:
    for _ in range(300): arquivo.write("x" * 1_000_000)
    arquivo.write("\n")
print(n)
PY
)
[ "$(du -sm --apparent-size "$lugar/registros" | cut -f1)" -ge 476 ] || falha "Os registros inventados não chegaram a 200 MB, mais a linha de 300."

porta=$(porta_livre)
inicio=$(date +%s%N)
liga grande "$lugar/diario.db" "$porta" -Xmx512m
espera_no_ar grande "$porta"
pede() { # pede <caminho>: a resposta fica em $lugar/pagina
  curl -sf --noproxy '*' -m 1 -o "$lugar/pagina" "http://localhost:$porta$1" ||
    falha "$1 não respondeu em 1 segundo durante a leitura: $(tail -3 "$lugar/grande.log")"
}
vezes=0
while pede '/busca?texto=token'; pede '/?dia=2026-12-23'; grep -qE 'Lendo|Procurando' "$lugar/pagina"; do
  vezes=$((vezes + 1))
  [ $((($(date +%s%N) - inicio) / 1000000000)) -lt 60 ] || falha "A leitura passou de 60 segundos: $(grep -o 'Lendo[^<]*' "$lugar/pagina")"
  sleep 0.2
done
levou=$((($(date +%s%N) - inicio) / 1000000000))
[ $vezes -ge 5 ] || falha "A leitura acabou antes de as páginas serem conferidas: $vezes vezes."
grep -qF "Rodou $acoes outros comandos" "$lugar/pagina" || falha "Esperava $acoes ações. A página: $(pagina_da "$porta")"
grep -qF 'arquivo enorme.jsonl, linha 1' "$lugar/grande.log" || falha "O log não contou da linha enorme: $(tail -3 "$lugar/grande.log")"
! grep -qE 'ERROR|OutOfMemory' "$lugar/grande.log" || { echo "O programa reclamou:"; cat "$lugar/grande.log"; exit 1; }
echo "200 MB em $levou s, com $vezes conferências das páginas durante a leitura."
