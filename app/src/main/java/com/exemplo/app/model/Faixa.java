package com.exemplo.app.model;

/** Um pedaço de um texto: da posição inicial até antes da final. */
record Faixa(int inicio, int fim) {

    boolean vazia() {
        return fim <= inicio;
    }
}
