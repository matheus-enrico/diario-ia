#!/usr/bin/env bash
# Põe no diário o volume da seção 8 do SPEC, inventado na hora, e espera o programa ler tudo: 200.000 ações, sendo
# 5.000 num dia só, e 50.000 mensagens com a palavra "volumoso". O que ele escreve são os cabeçalhos dos pedidos do MCP.
# Quem usa é desempenho.json, uma vez por medida: só a primeira cria os dados.

pasta="$ENTRADA_APP/volume"
dia=2025-06-10
if [ ! -d "$pasta" ]; then
  novo=$(mktemp -d)
  python3 -I - "$novo" "$dia" <<'PY'
import datetime, json, random, sys

pasta, cheio = sys.argv[1], datetime.date.fromisoformat(sys.argv[2])
sorteio = random.Random(19)
PALAVRAS = "o login falha com erro depois de renovar token banco página migração teste arquivo pedido cliente estoque preço rota tela".split()
# Os primeiros projetos fazem de tudo; o último só roda comandos, e a conta dele é a que a medida confere.
PROJETOS = [f"projeto-{n}" for n in range(9)] + ["volume-certo"]


def uso(n, p, projeto):
    """A ferramenta, o que ela recebe e se deu certo."""
    if projeto == "volume-certo":
        return "Bash", {"command": f"npm start -- --porta {n}"}, True
    raiz = f"/home/ana/{projeto}"
    tipo = sorteio.randrange(20)
    if tipo < 6: return "Edit", {"file_path": f"{raiz}/src/Classe{sorteio.randrange(400)}.java", "old_string": "a", "new_string": "b"}, tipo > 0
    if tipo < 10: return "Read", {"file_path": f"{raiz}/src/Classe{sorteio.randrange(400)}.java"}, True
    if tipo < 12: return "Bash", {"command": f"mvn test -Dtest=Classe{n}"}, tipo == 10
    if tipo == 12: return "Bash", {"command": f"rm -rf /tmp/sobra-{n}"}, True
    if tipo == 13: return "Bash", {"command": f"npm install pacote-{n}"}, True
    if tipo == 14: return "WebFetch", {"url": f"https://site{sorteio.randrange(60)}.example/pagina"}, True
    if tipo == 15: return "Read", {"file_path": f"{raiz}/config/{sorteio.randrange(20)}/.env"}, True
    if tipo == 16: return "Bash", {"command": "mvn -q package"}, True
    return "Bash", {"command": f"git log --oneline -{n} && ls src | sort"}, True


def dia(data, primeira, acoes, mensagens):
    """Um arquivo por projeto. Cada sessão tem 100 ações, espalhadas pelas mesmas oito horas."""
    arquivos = [open(f"{pasta}/{data}-{projeto}.jsonl", "w") for projeto in PROJETOS]
    inicio = datetime.datetime.combine(data, datetime.time(12))
    def linha(p, numero, tipo, codigo, conteudo):
        hora = inicio + datetime.timedelta(milliseconds=numero * (8 * 3600 * 1000 // max(acoes, mensagens)))
        json.dump({"type": tipo, "uuid": codigo, "sessionId": f"volume-{data}-{p}-{numero // 1000}", "cwd": f"/home/ana/{PROJETOS[p]}",
                   "timestamp": hora.isoformat(timespec="milliseconds") + "Z", "isSidechain": False,
                   "message": {"role": tipo, "content": conteudo}}, arquivos[p], ensure_ascii=False)
        arquivos[p].write("\n")
    for i in range(acoes):
        n, p = primeira + i, i % len(PROJETOS)
        ferramenta, entrada, certo = uso(n, p, PROJETOS[p])
        linha(p, i, "assistant", f"va{n}", [{"type": "tool_use", "id": f"toolu_volume_{n}", "name": ferramenta, "input": entrada}])
        linha(p, i, "user", f"vr{n}", [{"type": "tool_result", "tool_use_id": f"toolu_volume_{n}", "is_error": not certo, "content": "ok"}])
    for i in range(mensagens):
        n, p = primeira + i, i % len(PROJETOS)
        texto = " ".join(sorteio.choices(PALAVRAS, k=sorteio.randrange(20, 90)) + ["volumoso"])
        linha(p, i, "assistant" if i % 2 else "user", f"vm{n}", texto if i % 2 == 0 else [{"type": "text", "text": texto}])
    for arquivo in arquivos: arquivo.close()


dia(cheio, 0, 5000, 1000)
for d in range(195):
    dia(cheio - datetime.timedelta(days=d + 1), 5000 + d * 1000, 1000, 252 if d < 55 else 251)
PY
  chmod a+rx "$novo"
  mv "$novo" "$pasta"
fi

pagina() { curl -sf --noproxy '*' -m 10 "$URL_APP$1" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }
limite=$((SECONDS + 150))
until grep -qF ' 50000 mensagens encontradas ' <<< "$(pagina '/busca?texto=volumoso')" && ! grep -q 'Lendo registros' <<< "$(pagina "/?dia=$dia")"; do
  [ $SECONDS -lt $limite ] || { echo "O programa não leu o volume a tempo: $(pagina "/?dia=$dia" | cut -c1-300)" >&2; exit 1; }
  sleep 1
done
echo 'Accept: application/json, text/event-stream'
