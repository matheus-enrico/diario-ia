package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Acha o valor de uma opção de comando, venha ele na mesma palavra ou na seguinte. */
final class Argumentos {

    private static final Pattern VIRGULA = Pattern.compile("\\s*+,\\s*+");
    private static final Pattern NA_LISTA = Pattern.compile("(?<=[\\[,]\\s{0,20}\\\\{0,7}[\"'`]?)-");
    /** Em YAML, cada palavra vem numa linha que começa com um traço. */
    private static final Pattern NO_YAML = Pattern.compile("(?<=\\n[ \\t]{0,40}-[ \\t]{1,8}[\"']?)-");
    private static final Pattern LINHA_DO_YAML = Pattern.compile("[ \\t]*+\\r?+\\n[ \\t]*+-[ \\t]++");
    private static final Pattern OPCAO = Pattern.compile("\\\\*+[\"'`]-(?:-[A-Za-z][\\w-]*+(?:=|\\\\*+[\"'`])|[A-Za-z]\\\\*+[\"'`])"
            + "|-(?:-[A-Za-z][\\w-]*+|[A-Za-z]{1,3}+)(?=[=,\\s\"'`\\\\]|$)");

    private final Letras letras;
    private final Palavras palavras;

    Argumentos(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
    }

    /** Onde começa a palavra que vem depois da opção, ou -1. A opção pode estar entre aspas, que não mudam nada. */
    int seguinte(int inicio, int fim, AspasAbertas fora) {
        Aspa abre = fora.queAbremEm(inicio);
        Aspa fecha = letras.aspa(fim);
        boolean citada = abre != null && fecha != null && abre.fechaCom(fecha);
        int depois = citada ? fecha.fim() : fim;
        int seguinte = -1;
        if (letras.comeca(NO_YAML, inicio)) {
            seguinte = letras.fim(LINHA_DO_YAML, depois);
        }
        if (seguinte < 0 && letras.comeca(NA_LISTA, inicio)) {
            seguinte = letras.fim(VIRGULA, depois);
        }
        int espacos = letras.espacos(depois);
        return seguinte < 0 && espacos > depois ? espacos : seguinte;
    }

    boolean opcao(int inicio) {
        return letras.comeca(OPCAO, inicio);
    }

    /** Onde fecha a palavra que abriu aspas logo antes da opção: em {@code "--senha=a b"}, o espaço é do valor. -1 se não abriu. */
    int fimEntreAspas(int inicio, AspasAbertas fora) {
        Aspa abre = fora.queAbremEm(inicio);
        Aspa fecha = abre == null ? null : palavras.fechamento(abre, fora);
        return fecha == null ? -1 : fecha.inicio();
    }
}
