package com.exemplo.app.model;

/** Um pedaço de um texto: da posição inicial até antes da final. */
public record Faixa(int inicio, int fim) {

    /** Há um segredo, mas não dá para ter certeza de onde ele termina: some o texto inteiro. */
    static final Faixa TUDO = new Faixa(0, Integer.MAX_VALUE);

    static Faixa nada(int posicao) {
        return new Faixa(posicao, posicao);
    }

    boolean vazia() {
        return fim <= inicio;
    }
}
