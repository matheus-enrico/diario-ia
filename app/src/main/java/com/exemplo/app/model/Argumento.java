package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Acha o valor de uma opção de comando na palavra seguinte, como em {@code --password x}. */
final class Argumento {

    static final int NENHUM = -1;

    private static final Pattern ESPACOS = Pattern.compile("(?:[ \\t]|\\\\++\\r?+\\n)++");
    private static final Pattern FECHA_ASPAS = Pattern.compile("(?:\\\\*+[\"'`])++");
    /** Numa lista, a palavra seguinte vem depois de uma vírgula ou, em YAML, na linha de baixo. */
    private static final Pattern VIRGULA = Pattern.compile("\\s*+,\\s*+");
    private static final Pattern LINHA_DE_BAIXO = Pattern.compile("[ \\t]*+\\r?+(?:\\n|\\\\n)[ \\t]*+-[ \\t]++");
    /** Outra opção, ou o fim do comando. A vírgula pode ser o começo do valor, se há algo colado nela. */
    private static final Pattern SEM_VALOR = Pattern.compile("[&|;<>)]|,(?:[\\s\"'`]|\\z)|\\s|\\z|(?:\\\\*+[\"'`])*+-(?:-[A-Za-z][\\w-]*+|[A-Za-z]{1,3}+)"
            + "(?=[=,\\s\"'`\\\\]|\\z)");

    private final Valor valor;

    Argumento(Valor valor) {
        this.valor = valor;
    }

    /** Onde ele começa, ou {@link #NENHUM}. A opção pode estar entre aspas, que não mudam nada. */
    int seguinte(int opcao, int fim) {
        boolean citada = Aspas.aspas(valor.letra(opcao - 1));
        int fechou = citada ? valor.fim(FECHA_ASPAS, fim) : -1;
        int depois = Math.max(fim, fechou);
        int inicio = valor.fim(ESPACOS, depois);
        char antes = antes(opcao);
        if (antes == '-' && valor.comeca(LINHA_DE_BAIXO, depois)) {
            inicio = valor.fim(LINHA_DE_BAIXO, depois);
        } else if (fechou >= 0 || "[({,".indexOf(antes) >= 0) {
            inicio = Math.max(inicio, valor.fim(VIRGULA, depois));
        }
        return inicio < 0 || valor.comeca(SEM_VALOR, inicio) ? NENHUM : inicio;
    }

    /** A última letra antes da opção, sem contar espaços nem aspas. */
    private char antes(int opcao) {
        int i = opcao - 1;
        while (i >= 0 && (Aspas.aspas(valor.letra(i)) || Character.isWhitespace(valor.letra(i)) || valor.letra(i) == '\\')) {
            i--;
        }
        return valor.letra(i);
    }
}
