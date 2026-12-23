#!/usr/bin/env bash
# Impede duas cópias com o mesmo banco, mesmo por um atalho, e a primeira continua funcionando.

curl -sf --noproxy '*' -m 5 -o /dev/null "$URL_APP/" || { echo "A página não respondeu."; exit 1; }
source roteiros/_copia.sh

mkdir "$lugar/registros" "$lugar/dados"
cp entrada/-home-bruno-blog/*.jsonl "$lugar/registros/"
# A trava deixada aberta por uma versão antiga: fechar a permissão dela não pode soltá-la.
install -m 666 /dev/null "$lugar/dados/diario.db.trava"
primeira=$(porta_livre)
liga primeira "$lugar/dados/diario.db" "$primeira"
espera_no_ar primeira "$primeira"

ln -s "$lugar/dados" "$lugar/atalho-de-pasta"
ln -s "$lugar/dados/diario.db" "$lugar/atalho.db"
liga mesmo-caminho "$lugar/dados/diario.db" "$(porta_livre)"; um=$copia
liga pasta-por-atalho "$lugar/atalho-de-pasta/diario.db" "$(porta_livre)"; dois=$copia
liga banco-por-atalho "$lugar/atalho.db" "$(porta_livre)"; tres=$copia
saiu_com_frase mesmo-caminho "$um" 'Outra cópia do programa' SQLITE_ARQUIVO
saiu_com_frase pasta-por-atalho "$dois" 'Outra cópia do programa' SQLITE_ARQUIVO
saiu_com_frase banco-por-atalho "$tres" 'Outra cópia do programa' SQLITE_ARQUIVO

grep -qF ' blog Acessou o site spring.io Rodou 1 outro comando ' <<< "$(pagina_da "$primeira")" || falha "A primeira cópia parou de funcionar: $(pagina_da "$primeira")"
integro "$lugar/dados/diario.db"
