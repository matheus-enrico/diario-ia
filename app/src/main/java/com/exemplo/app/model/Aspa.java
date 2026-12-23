package com.exemplo.app.model;

/**
 * Aspas, com as barras que são delas.
 *
 * @param inicio a primeira barra delas, ou as próprias aspas se não houver barra
 * @param nivel quantos textos entre aspas há em volta: 0 em {@code "}, 1 em {@code \"}, 2 em {@code \\\"}
 */
record Aspa(int inicio, int posicao, char tipo, int nivel) {

    /**
     * O tipo de {@code '\''}, que o terminal lê como uma aspa simples dentro de um texto entre aspas simples. Não fecha esse
     * texto: é do comando que está dentro dele, como em {@code sh -c 'x --senha='\''a b'\'' && ls'}.
     */
    static final char ESCAPADA = '\u2019';

    static boolean aspas(char letra) {
        return letra == '"' || letra == '\'' || letra == '`';
    }

    int fim() {
        return posicao + 1;
    }

    /** Aspas simples sem barra antes: dentro delas o terminal lê a barra como letra comum. */
    boolean simples() {
        return tipo == '\'' && nivel == 0;
    }

    /** Se dentro delas a barra é uma letra comum. */
    boolean barraComum() {
        return simples() || tipo == ESCAPADA;
    }

    /** Se estas, abertas, são fechadas pelas outras. */
    boolean fechaCom(Aspa outra) {
        return tipo == outra.tipo && (nivel == outra.nivel || simples());
    }

    /** Se o texto que estas abriram não passa das outras: são as que o fecham, ou as de um texto mais de fora. */
    boolean acabaEm(Aspa outra) {
        return tipo == outra.tipo && outra.nivel <= nivel;
    }
}
