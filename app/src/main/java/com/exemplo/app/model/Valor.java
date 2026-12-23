package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Lê o valor de um nome: uma palavra ou uma lista. */
final class Valor {

    private static final Pattern OBJETO = Pattern.compile("\\{\\s*+(?:}|\\\\*+[\"'`][^\"'`\\n]{0,200}+[\"'`]\\s{0,20}+:)");
    private static final Pattern CREDENCIAIS = Pattern.compile("[\\w.-]*?credential", Pattern.CASE_INSENSITIVE);
    /** O que vem depois de uma lista sem ser parte dela. */
    private static final String FRONTEIRAS = ",;&|)]}>\"'`\\.:";

    private final Letras letras;
    private final Palavras palavras;
    private final Listas listas;

    Valor(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.listas = new Listas(letras, palavras);
    }

    Faixa le(int nome, int inicio, AspasAbertas fora, Marcas marcas) {
        // Só "credentials" costuma dar nome a um objeto com dados comuns: os segredos de dentro têm o nome deles.
        if (letras.comeca(OBJETO, inicio) && letras.comeca(CREDENCIAIS, nome)) {
            return new Faixa(inicio, inicio);
        }
        int fimDaLista = listas.fim(inicio, fora, marcas);
        if (fimDaLista < 0) {
            return palavras.le(inicio, fora);
        }
        boolean acabou = letras.espaco(fimDaLista) || FRONTEIRAS.indexOf(letras.letra(fimDaLista)) >= 0;
        return new Faixa(inicio, acabou ? fimDaLista : palavras.le(fimDaLista, fimDaLista, fora).fim());
    }
}
