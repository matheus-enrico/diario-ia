package com.exemplo.app.service.comando;

import java.util.List;

/**
 * Um comando do texto, e o que há entre ele e os vizinhos.
 *
 * @param abre quantos parênteses abrem logo antes dele: o que muda lá dentro não vale do lado de fora
 */
record Comando(List<Palavra> palavras, int abre, Fim fim) {

    /** O que vem depois. */
    enum Separacao {
        NADA,
        E,
        OU,
        BARRA_VERTICAL,
        SEGUNDO_PLANO,
        /** Ponto e vírgula ou quebra de linha. */
        LINHA
    }

    /** @param fecha quantos parênteses fecham logo depois */
    record Fim(int fecha, Separacao separacao) {

        static final Fim NENHUM = new Fim(0, Separacao.NADA);
    }

    Comando seguidoDe(Separacao separacao) {
        return fim.separacao() == Separacao.NADA ? new Comando(palavras, abre, new Fim(fim.fecha(), separacao)) : this;
    }

    Comando fechado() {
        return new Comando(palavras, abre, new Fim(fim.fecha() + 1, fim.separacao()));
    }
}
