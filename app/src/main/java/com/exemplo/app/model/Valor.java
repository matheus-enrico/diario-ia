package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Lê o valor de um nome: uma palavra, uma lista ou, em YAML, as linhas de baixo. */
final class Valor {

    /** Um objeto não é o valor: os segredos de dentro têm nome próprio. Em "{!@#x", a chave faz parte da senha. */
    private static final Pattern OBJETO = Pattern.compile(
            "\\{(?:\\s|$|}(?![\\p{L}\\p{N}])|\\\\*+[\"'`][^\"'`\\n]{0,200}+[\"'`]\\s{0,20}+:)");
    private static final Pattern ITEM = Pattern.compile("[ \\t]*+\\r?+\\n[ \\t]*+-[ \\t]++(?![\\w.-]{1,60}+:(?:\\s|$))(?=\\S)");
    private static final Pattern BLOCO = Pattern.compile("[ \\t]*+[|>][+-]?+\\d?+[+-]?+[ \\t]*+\\r?+\\n");

    private final Letras letras;
    private final Palavras palavras;
    private final Listas listas;

    Valor(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.listas = new Listas(letras, palavras);
    }

    Faixa le(int inicio, AspasAbertas fora) {
        if (letras.comeca(OBJETO, inicio)) {
            return new Faixa(inicio, inicio);
        }
        int fimDaLista = listas.fim(inicio, fora);
        if (fimDaLista < 0) {
            return palavras.le(inicio, fora);
        }
        // Depois da lista, letras grudadas ainda são do mesmo valor.
        return letras.letraOuNumero(fimDaLista) ? palavras.le(inicio, fimDaLista, fora) : new Faixa(inicio, fimDaLista);
    }

    /** Marca os itens com traço ou o bloco recuado das linhas de baixo. Devolve onde eles terminam, ou -1 se não há. */
    int marcaYaml(int nome, int inicio, AspasAbertas fora, Marcas marcas) {
        int linhas = letras.fim(BLOCO, inicio);
        if (linhas >= 0) {
            return marcaBloco(recuo(nome), linhas, marcas);
        }
        int fim = -1;
        int item = letras.fim(ITEM, inicio);
        while (item >= 0) {
            Faixa segredo = le(item, fora.ate(item));
            marcas.marca(segredo);
            fim = letras.fimDaLinha(Math.max(item, segredo.fim()));
            item = letras.fim(ITEM, fim);
        }
        return fim;
    }

    /** O bloco é das linhas mais recuadas do que a do nome, com as vazias no meio. */
    private int marcaBloco(int recuo, int inicio, Marcas marcas) {
        int fim = inicio;
        int linha = inicio;
        while (linha < letras.tamanho()) {
            int texto = letras.espacos(linha);
            int fimDaLinha = letras.fimDaLinha(texto);
            boolean vazia = letras.espaco(texto);
            if (!vazia && texto - linha <= recuo) {
                break;
            }
            if (!vazia) {
                marcas.marca(new Faixa(texto, fimDaLinha));
                fim = fimDaLinha;
            }
            linha = fimDaLinha + 1;
        }
        return fim;
    }

    private int recuo(int nome) {
        int linha = letras.texto().lastIndexOf('\n', Math.max(0, nome - 1)) + 1;
        return letras.espacos(linha) - linha;
    }
}
