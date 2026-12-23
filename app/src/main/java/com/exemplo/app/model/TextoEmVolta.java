package com.exemplo.app.model;

/** O texto entre aspas em volta de um nome: diz se o nome faz parte de uma palavra só, e onde ela fecha. */
final class TextoEmVolta {

    private static final String SEPARAM_CAMPOS = "&?;,";
    private static final int MAIOR_PALAVRA = 1_000;

    private final Letras letras;
    private final Palavras palavras;
    private final AspasAbertas abertas;
    /** Para cada profundidade, as últimas aspas que abriram e as que fecham estas: procurar de novo a cada nome trava. */
    private final Aspa[] abriu = new Aspa[AspasAbertas.MAIS_FUNDO];
    private final Aspa[] fechou = new Aspa[AspasAbertas.MAIS_FUNDO];

    TextoEmVolta(Letras letras, Palavras palavras, AspasAbertas abertas) {
        this.letras = letras;
        this.palavras = palavras;
        this.abertas = abertas;
    }

    /**
     * Se o nome e o valor são um pedaço de uma palavra entre aspas, como em {@code "senha=a b"} e {@code "x=1&senha=a b"}. Em
     * {@code sh -c "roda --senha=a b"}, o nome já é de outra palavra.
     */
    boolean mesmaPalavra(int nome) {
        if (abertas.quantas() == 0 || abertas.noParentese()) {
            return false;
        }
        int inicio = abertas.aberta(abertas.quantas() - 1).fim();
        if (inicio >= nome || SEPARAM_CAMPOS.indexOf(letras.letra(nome - 1)) >= 0) {
            return true;
        }
        int i = nome;
        while (i > inicio && nome - i < MAIOR_PALAVRA && !letras.espaco(i - 1)) {
            i--;
        }
        return !letras.espaco(i - 1) || letras.espacosAntes(i) <= inicio;
    }

    /** As aspas que fecham as últimas que abriram, ou nulo. */
    Aspa fecho(int desde) {
        return fecho(abertas.quantas() - 1, desde);
    }

    /**
     * Onde fecham as primeiras aspas em volta, ou o fim do texto. As de fora de um {@code $(} não contam: iguais a elas, lá
     * dentro, abrem outro texto.
     */
    int limite(int desde) {
        for (int i = abertas.quantas() - 1; i >= 0 && abertas.aberta(i).tipo() != '('; i--) {
            Aspa fecha = fecho(i, desde);
            if (fecha != null) {
                return fecha.inicio();
            }
        }
        return letras.tamanho();
    }

    private Aspa fecho(int profundidade, int desde) {
        Aspa abre = abertas.aberta(profundidade);
        boolean sabido = abre.equals(abriu[profundidade]) && (fechou[profundidade] == null || fechou[profundidade].inicio() >= desde);
        if (!sabido) {
            abriu[profundidade] = abre;
            fechou[profundidade] = palavras.fechamento(abre, desde, abertas);
        }
        return fechou[profundidade];
    }
}
