package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Acha o valor de uma opção de comando, venha ele na mesma palavra ou na seguinte. */
final class Argumentos {

    private static final Pattern VIRGULA = Pattern.compile("\\s*+,\\s*+");
    private static final Pattern LINHA_DO_YAML = Pattern.compile("[ \\t]*+\\r?+\\n[ \\t]*+-[ \\t]++");
    private static final Pattern OPCAO = Pattern.compile(Letras.ASPAS + "-(?:-[A-Za-z][\\w-]*+(?:=|" + Letras.ASPAS + ")|[A-Za-z]"
            + Letras.ASPAS + ")|-(?:-[A-Za-z][\\w-]*+|[A-Za-z]{1,3}+)(?=[=,\\s\"'`\\\\]|$)");

    private final Letras letras;
    private final Palavras palavras;
    private final Yaml yaml;

    Argumentos(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.yaml = new Yaml(letras, palavras);
    }

    /** Onde começa a palavra que vem depois da opção, ou -1. A opção pode estar entre aspas, que não mudam nada. */
    int seguinte(int inicio, int fim, AspasAbertas fora) {
        Aspa abre = fora.queAbremEm(inicio);
        Aspa fecha = letras.aspa(fim);
        boolean citada = abre != null && fecha != null && abre.fechaCom(fecha);
        int depois = citada ? fecha.fim() : fim;
        int seguinte = naLinhaDeBaixo(inicio, depois);
        if (seguinte < 0 && (citada || naLista(inicio))) {
            seguinte = letras.fim(VIRGULA, depois);
        }
        int espacos = letras.espacos(depois);
        return seguinte < 0 && espacos > depois ? espacos : seguinte;
    }

    /** Em YAML, cada palavra vem numa linha que começa com um traço. */
    private int naLinhaDeBaixo(int inicio, int depois) {
        Aspa aspa = letras.aspaAntes(inicio);
        int traco = letras.espacosAntes(aspa == null ? inicio : aspa.inicio()) - 1;
        return letras.letra(traco) == '-' && letras.espaco(traco + 1) ? letras.fim(LINHA_DO_YAML, depois) : -1;
    }

    private boolean naLista(int inicio) {
        int i = inicio;
        while (letras.espaco(i - 1) && i > 0) {
            i--;
        }
        return i > 0 && "[,({".indexOf(letras.letra(i - 1)) >= 0;
    }

    /** O valor na palavra seguinte, que em YAML é a linha toda. */
    Faixa le(int seguinte, int fimDaOpcao, AspasAbertas fora) {
        boolean linhaToda = letras.aspa(seguinte) == null && !letras.mesmaLinha(fimDaOpcao, seguinte) && yaml.item(seguinte);
        return linhaToda ? yaml.linha(seguinte, palavras.fimDaLinha(seguinte, fora)) : palavras.le(seguinte, fora);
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
