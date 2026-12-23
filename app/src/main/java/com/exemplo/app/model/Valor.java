package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Lê o valor de um nome: uma palavra ou uma lista. */
final class Valor {

    private static final Pattern OBJETO = Pattern.compile("\\{\\s*+(?:}|" + Letras.ASPAS + "[^\"'`\\n]{0,200}+[\"'`]\\s{0,20}+:)");
    private static final Pattern CREDENCIAIS = Pattern.compile("[\\w.-]*?credential", Pattern.CASE_INSENSITIVE);
    /** Em JSON sem espaços, o que vem depois da lista é outro campo: {@code ["x"]},"nome":1}. */
    private static final Pattern OUTRO_CAMPO = Pattern.compile("[)\\]}]*+,[\\s\"'`\\\\{\\[]");

    private final Letras letras;
    private final Palavras palavras;
    private final Listas listas;
    /** O fim do último objeto lido: os que estão dentro dele já foram vistos. */
    private int objetoAte;

    Valor(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.listas = new Listas(letras, palavras);
    }

    Faixa le(int nome, int inicio, AspasAbertas fora, Marcas marcas) {
        // Só "credentials" costuma dar nome a um objeto com dados comuns. Dele somem os valores compridos, com letra e número.
        if (letras.comeca(OBJETO, inicio) && letras.comeca(CREDENCIAIS, nome)) {
            objetoAte = inicio < objetoAte ? objetoAte : listas.fim(inicio, fora, marcas);
            return new Faixa(inicio, inicio);
        }
        int fimDaLista = listas.fim(inicio, fora, marcas);
        if (fimDaLista < 0) {
            return palavras.le(inicio, fora);
        }
        // O que parece lista pode ser só o começo da senha: "{abc}&x".
        return new Faixa(inicio, letras.comeca(OUTRO_CAMPO, fimDaLista) ? fimDaLista : palavras.le(fimDaLista, fimDaLista, fora).fim());
    }
}
