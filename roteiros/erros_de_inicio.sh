#!/usr/bin/env bash
# Quando não consegue ligar, diz em uma frase o que houve e o que mudar, sem erro técnico.

curl -sf --noproxy '*' -m 5 -o /dev/null "$URL_APP/" || { echo "A página não respondeu."; exit 1; }
source roteiros/_copia.sh

mkdir "$lugar/registros" "$lugar/fechada"
echo 'isto não é um banco, é só um texto comprido o bastante para o banco olhar e recusar' > "$lugar/texto.db"
chmod 500 "$lugar/fechada"
mkfifo "$lugar/fila.db" "$lugar/5.db.trava"
ln -s /proc/version "$lugar/de-outra-pessoa.db"
ocupada=${URL_APP##*:}

declare -A processo
caso() { liga "$@"; processo[$1]=$copia; }
caso porta-ocupada "$lugar/1.db" "$ocupada"
caso porta-com-letras "$lugar/2.db" abc
caso porta-grande-demais "$lugar/3.db" 70000
caso banco-que-e-pasta "$lugar/registros" 0
caso banco-que-e-texto "$lugar/texto.db" 0
caso banco-em-pasta-fechada "$lugar/fechada/diario.db" 0
caso banco-que-e-fila "$lugar/fila.db" 0
caso trava-que-e-fila "$lugar/5.db" 0
caso banco-de-outra-pessoa "$lugar/de-outra-pessoa.db" 0
caso banco-sem-nome "" 0
ENTRADA_DA_COPIA='' caso registros-sem-nome "$lugar/4.db" 0

saiu_com_frase porta-ocupada "${processo[porta-ocupada]}" "A porta $ocupada já está em uso" SERVER_PORT
saiu_com_frase porta-com-letras "${processo[porta-com-letras]}" SERVER_PORT 'número de 0 a 65535'
saiu_com_frase porta-grande-demais "${processo[porta-grande-demais]}" SERVER_PORT 'número de 0 a 65535'
saiu_com_frase banco-que-e-pasta "${processo[banco-que-e-pasta]}" 'Não consegui abrir o banco' SQLITE_ARQUIVO
saiu_com_frase banco-que-e-texto "${processo[banco-que-e-texto]}" 'Não consegui abrir o banco' SQLITE_ARQUIVO
saiu_com_frase banco-em-pasta-fechada "${processo[banco-em-pasta-fechada]}" 'Não consegui abrir o banco' SQLITE_ARQUIVO
saiu_com_frase banco-que-e-fila "${processo[banco-que-e-fila]}" 'fila.db não é um arquivo comum' SQLITE_ARQUIVO
saiu_com_frase trava-que-e-fila "${processo[trava-que-e-fila]}" '5.db.trava não é um arquivo comum' SQLITE_ARQUIVO
saiu_com_frase banco-de-outra-pessoa "${processo[banco-de-outra-pessoa]}" 'é de outra pessoa' SQLITE_ARQUIVO
saiu_com_frase banco-sem-nome "${processo[banco-sem-nome]}" SQLITE_ARQUIVO vazio
saiu_com_frase registros-sem-nome "${processo[registros-sem-nome]}" PASTA_ENTRADA vazio
grep -qF 'isto não é um banco' "$lugar/texto.db" || falha "O programa mexeu num arquivo que não é dele."
