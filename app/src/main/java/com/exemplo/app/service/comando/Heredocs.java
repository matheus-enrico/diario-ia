package com.exemplo.app.service.comando;

import java.util.ArrayDeque;
import java.util.Queue;

/** Os textos que começam na linha de baixo de um {@code <<FIM}. São conteúdo, e nunca comando. */
final class Heredocs {

    private static final String BRANCOS = " \t";
    private static final String DEPOIS_DA_MARCA = " \t\r\n;|&<>()";

    private final String texto;
    private final Queue<Marca> esperados = new ArrayDeque<>();

    private record Marca(String fim, boolean comTabs) {
    }

    Heredocs(String texto) {
        this.texto = texto;
    }

    /** Lê a marca de fim, depois do {@code <<}, e devolve a posição seguinte. */
    int anota(int depoisDoSinal) {
        boolean comTabs = texto.startsWith("-", depoisDoSinal);
        int inicio = depoisDoSinal + (comTabs ? 1 : 0);
        while (inicio < texto.length() && BRANCOS.indexOf(texto.charAt(inicio)) >= 0) {
            inicio++;
        }
        int i = inicio;
        StringBuilder fim = new StringBuilder();
        while (i < texto.length() && DEPOIS_DA_MARCA.indexOf(texto.charAt(i)) < 0) {
            i = pedacoDaMarca(i, fim);
        }
        if (i > inicio) {
            esperados.add(new Marca(fim.toString(), comTabs));
        }
        return i;
    }

    /** As aspas e as barras da marca não fazem parte dela. */
    private int pedacoDaMarca(int i, StringBuilder fim) {
        char letra = texto.charAt(i);
        if (letra == '\'' || letra == '"') {
            int fecha = texto.indexOf(letra, i + 1);
            fecha = fecha < 0 ? texto.length() : fecha;
            fim.append(texto, i + 1, fecha);
            return Math.min(fecha + 1, texto.length());
        }
        fim.append(letra == '\\' ? "" : letra);
        return i + 1;
    }

    /** No começo de uma linha, pula os textos anotados na de cima. Sem a marca de fim, vão até o fim. */
    int pula(int comecoDaLinha) {
        int i = comecoDaLinha;
        while (!esperados.isEmpty() && i < texto.length()) {
            int fimDaLinha = texto.indexOf('\n', i);
            fimDaLinha = fimDaLinha < 0 ? texto.length() : fimDaLinha;
            if (acaba(esperados.element(), i, fimDaLinha)) {
                esperados.remove();
            }
            i = Math.min(fimDaLinha + 1, texto.length());
        }
        return i;
    }

    private boolean acaba(Marca marca, int inicio, int fimDaLinha) {
        int i = inicio;
        while (marca.comTabs() && i < fimDaLinha && texto.charAt(i) == '\t') {
            i++;
        }
        int fim = fimDaLinha > i && texto.charAt(fimDaLinha - 1) == '\r' ? fimDaLinha - 1 : fimDaLinha;
        return fim - i == marca.fim().length() && texto.startsWith(marca.fim(), i);
    }
}
