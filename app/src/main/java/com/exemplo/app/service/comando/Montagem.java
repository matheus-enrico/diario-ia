package com.exemplo.app.service.comando;

import java.util.ArrayList;
import java.util.List;

/** As palavras do comando que está sendo lido, com a última talvez ainda pela metade. */
final class Montagem {

    private static final int NENHUMA = -1;

    private final String texto;
    private List<Palavra> palavras = new ArrayList<>();
    private int comeco = NENHUMA;
    private boolean entreAspas;
    /** A próxima palavra é para onde vai a saída, ou de onde vem a entrada. */
    private boolean redireciona;

    Montagem(String texto) {
        this.texto = texto;
    }

    boolean noMeioDePalavra() {
        return comeco != NENHUMA;
    }

    boolean vazia() {
        return comeco == NENHUMA && palavras.isEmpty();
    }

    /** A letra desta posição é da palavra atual, ou começa uma. */
    void letra(int posicao) {
        comeco = noMeioDePalavra() ? comeco : posicao;
    }

    void aspas(int posicao) {
        letra(posicao);
        entreAspas = true;
    }

    /** O número colado no sinal, como em "2>", diz qual saída, e não é uma palavra. */
    void descartaNumero(int fim) {
        if (noMeioDePalavra() && texto.substring(comeco, fim).chars().allMatch(Character::isDigit)) {
            comeco = NENHUMA;
        }
    }

    void redireciona() {
        redireciona = true;
    }

    void fechaPalavra(int fim) {
        if (noMeioDePalavra() && !redireciona) {
            palavras.add(new Palavra(comeco, texto.substring(comeco, Math.min(fim, texto.length())), entreAspas));
        }
        redireciona &= !noMeioDePalavra();
        comeco = NENHUMA;
        entreAspas = false;
    }

    /** As palavras do comando que acaba aqui. As próximas são de outro. */
    List<Palavra> fechaComando(int fim) {
        fechaPalavra(fim);
        redireciona = false;
        List<Palavra> prontas = palavras;
        palavras = new ArrayList<>();
        return prontas;
    }
}
