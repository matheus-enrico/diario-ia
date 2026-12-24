# shellcheck shell=bash
# Para os roteiros que precisam ligar e derrubar o programa: sobem cópias próprias, com pasta, banco e porta seus.

programa=$PWD/app/target/no-ar.jar
lugar=$(mktemp -d)
copias=()
limpa() {
  local copia
  for copia in ${copias[@]+"${copias[@]}"}; do kill -9 "$copia" 2> /dev/null || true; done
  chmod -R u+rwx "$lugar"
  rm -rf "$lugar"
}
trap limpa EXIT

falha() { echo "$*"; exit 1; }
porta_livre() { python3 -I -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])'; }
# O dia dos registros que os roteiros usam.
pagina_da() { curl -sf --noproxy '*' -m 5 "http://localhost:$1/?dia=2026-12-23" | sed 's/<[^>]*>/ /g' | tr -s ' \n' ' '; }

liga() { # liga <nome> <banco> <porta> [opções do java...]: em segundo plano, com o log em $lugar/<nome>.log e o processo em $copia
  local nome=$1 banco=$2 porta=$3
  shift 3
  PASTA_ENTRADA=${ENTRADA_DA_COPIA-$lugar/registros} SQLITE_ARQUIVO=$banco SERVER_PORT=$porta \
    java "$@" -jar "$programa" > "$lugar/$nome.log" 2>&1 < /dev/null &
  copia=$!
  copias+=("$copia")
}
espera_no_ar() { # espera_no_ar <nome> <porta>
  local limite=$((SECONDS + 30))
  until pagina_da "$2" > /dev/null; do
    [ $SECONDS -lt $limite ] || { echo "A cópia $1 não subiu:"; cat "$lugar/$1.log"; exit 1; }
    sleep 0.1
  done
}
# saiu_com_frase <nome> <processo> <texto...>: terminou com código 1, com cada texto na mesma linha do log e sem pilha.
saiu_com_frase() {
  local nome=$1 codigo=0 linhas texto
  timeout 30 tail --pid="$2" -f /dev/null || falha "$nome: o programa continuou ligado"
  wait "$2" || codigo=$?
  shift 2
  [ $codigo -eq 1 ] || { echo "$nome: saiu com código $codigo"; cat "$lugar/$nome.log"; exit 1; }
  linhas=$(grep -F ERROR "$lugar/$nome.log" || true)
  for texto in "$@"; do linhas=$(grep -F -- "$texto" <<< "$linhas" || true); done
  [ -n "$linhas" ] || { echo "$nome: não achei a frase com: $*"; cat "$lugar/$nome.log"; exit 1; }
  ! grep -qE '^\s+at |Caused by|Exception' "$lugar/$nome.log" || { echo "$nome: mostrou erro técnico"; cat "$lugar/$nome.log"; exit 1; }
}
integro() { # integro <banco>
  [ "$(python3 -I -c 'import sqlite3, sys; print(sqlite3.connect(sys.argv[1]).execute("PRAGMA integrity_check").fetchone()[0])' "$1")" = ok ] ||
    falha "O banco ficou corrompido."
}
