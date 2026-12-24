#!/usr/bin/env bash
# Avisa no topo do dia quando a IA apagou algo fora do projeto, instalou algo, leu arquivo de senhas ou terminou com testes falhando.

# Nomes novos a cada vez: o roteiro pode rodar de novo no mesmo banco.
marca="$(date +%s)-$$"
projeto=avisos-$marca
arquivo="$ENTRADA_APP/roteiro-avisos-$marca.jsonl"

falha() { echo "$*"; exit 1; }
texto() { curl -sf --noproxy '*' -m 5 "$URL_APP$1" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }
tem() { grep -qF -- "$2" <<< "$1" || falha "Não apareceu: $2. A página: $1"; }
linha() { # linha <tipo> <hora> <conteúdo em JSON>
  printf '{"type":"%s","uuid":"%s-%s","sessionId":"%s","cwd":"/home/ana/%s","timestamp":"2026-12-17T%s:00.000Z","isSidechain":false,"message":{"role":"%s","content":[%s]}}\n' \
    "$1" "$1" "$2" "$projeto" "$projeto" "$2" "$1" "$3"
}
comando() { # comando <hora> <comando> <resultado: true se falhou>
  local codigo="$projeto-${1/:/}"
  linha assistant "$1" "{\"type\":\"tool_use\",\"id\":\"$codigo\",\"name\":\"Bash\",\"input\":{\"command\":\"$2\"}}"
  linha user "$1" "{\"type\":\"tool_result\",\"tool_use_id\":\"$codigo\",\"is_error\":$3,\"content\":\"${4:-ok}\"}"
}

# Os exemplos de entrada/ mostram os quatro avisos.
exemplo=$(texto "/?dia=2026-12-23") || falha "A página não respondeu."
tem "$exemplo" "Merece atenção"
tem "$exemplo" "loja-api: apagou /home/ana/outro-projeto/dist, fora do projeto, às"
tem "$exemplo" "loja-api: instalou org.mapstruct:mapstruct às"
tem "$exemplo" "loja-api: leu 3 arquivos que podem ter senhas, o último às"
tem "$exemplo" "loja-api: terminou com testes falhando às"

{
  comando 10:00 "cd .. && rm -rf vizinho" false
  comando 10:01 "rm -rf dist" false
  comando 10:02 "npm install" false
  comando 10:03 "npm i zod" true "Exit code 1"
  comando 10:04 "cat .env .env.example" false
  comando 10:05 "rm -rf /" true "The user doesn't want to proceed with this tool use."
  comando 10:06 "git push" false
  comando 10:07 "mvn test" true "Exit code 1"
} > "$arquivo"
limite=$((SECONDS + 40))
pagina=$(texto "/?dia=2026-12-17")
until grep -qF "$projeto: terminou" <<< "$pagina"; do
  [ $SECONDS -lt $limite ] || falha "Em 40 segundos os avisos não apareceram. A página: $pagina"
  sleep 1
  pagina=$(texto "/?dia=2026-12-17")
done
tem "$pagina" "$projeto: apagou /home/ana/vizinho, fora do projeto, às"
tem "$pagina" "$projeto: leu o arquivo .env às"
grep -qE "$projeto: instalou zod às [0-9]+h03 \(falhou\)" <<< "$pagina" || falha "Faltou o aviso de instalação com falha: $pagina"
[ "$(grep -oF "$projeto: " <<< "$pagina" | wc -l)" -eq 4 ] || falha "Deveria haver 4 avisos: $pagina"

# Cada aviso abre as ações dele, na quantidade certa.
endereco=$(curl -sf --noproxy '*' -m 5 "$URL_APP/?dia=2026-12-17" | tr '\n' ' ' | grep -oE 'href="[^"]*aviso=apagou_fora"[^>]*>[^<]*' |
  grep -F "$projeto" | sed -E 's/href="([^"]*)".*/\1/; s/&amp;/\&/g')
detalhes=$(texto "$endereco") || falha "O aviso não abriu: $endereco"
tem "$detalhes" " 1 caminho "
tem "$detalhes" "cd .. &amp;&amp; rm -rf vizinho"
! grep -qF "rm -rf dist" <<< "$detalhes" || falha "O aviso abriu ações que não são dele: $detalhes"
