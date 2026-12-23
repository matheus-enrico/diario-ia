package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * Diz se um texto com segredo é difícil: aspas dentro de aspas ou escapadas, YAML de várias linhas ou lista. Não tenta entender
 * nada disso. Na dúvida, é difícil, porque o preço é só esconder o texto inteiro.
 */
final class TextoDificil {

    private static final Pattern ASPAS_ESCAPADAS = Pattern.compile("\\\\[\"'`]");
    /** Um colchete que não é o de {@code cfg[nome]}, {@code =(}, {@code ("a"}, {@code {"a",} e {@code {a,}. */
    private static final Pattern LISTA = Pattern.compile("(?<![\\p{L}\\p{N}_\\]])\\[|[=(]\\s*+\\(|\\(\\s*+[\"'`]"
            + "|\\{\\s*+(?:[\"'`][^\"'`]{0,200}+[\"'`]|[^\\s\"'`:,{}]{0,200}+)\\s*+,");
    private static final Pattern ITEM = Pattern.compile("(?:^|\\n|\\\\n|[\"'`])[ \\t]*+-[ \\t]");
    private static final Pattern CAMPO = Pattern.compile("(?:^|\\n|\\\\n)[ \\t]*+"
            + "(?:[\\p{L}\\p{N}_./-]{1,200}+|[\"'][^\"'\\n]{1,200}+[\"'])[ \\t]*+:(?:\\s|\\\\n|$)");

    private TextoDificil() {
    }

    static boolean dificil(String texto) {
        boolean linhas = texto.contains("\n") || texto.contains("\\n");
        return aspasConfusas(texto) || LISTA.matcher(texto).find() || ITEM.matcher(texto).find() || linhas && CAMPO.matcher(texto).find();
    }

    static boolean aspasConfusas(String texto) {
        return new Aspas(texto).ate(texto.length()).confusas() || ASPAS_ESCAPADAS.matcher(texto).find();
    }
}
