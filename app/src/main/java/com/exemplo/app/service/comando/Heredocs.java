package com.exemplo.app.service.comando;

import java.util.ArrayDeque;
import java.util.Queue;

/** Os textos que começam na linha de baixo de um {@code <<FIM}. São conteúdo, e nunca comando. */
final class Heredocs {

    private final String texto;
    private final Queue<Marca> esperados = new ArrayDeque<>();

    private record Marca(String fim, boolean comTabs) {
    }

    Heredocs(String texto) {
        this.texto = texto;
    }

    /** Lê a marca de fim, depois do {@code <<}, e devolve a posição seguinte. */
    int anota(int depoisDoSinal) {
        int i = depoisDoSinal;
        boolean comTabs = texto.startsWith("-", i);
        i += comTabs ? 1 : 0;
        while (i < texto.length() && (texto.charAt(i) == ' ' || texto.charAt(i) == '\t')) {
            i++;
        }
        int inicio = i;
        StringBuilder fim = new StringBuilder();
        while (i < texto.length() && " \t\r\n;|&<>()".indexOf(texto.charAt(i)) < 0) {
            char letra = texto.charAt(i);
            if (letra == '\'' || letra == '"') {
                int fecha = texto.indexOf(letra, i + 1);
                fecha = fecha < 0 ? texto.length() : fecha;
                fim.append(texto, i + 1, fecha);
                i = fecha;
            } else if (letra != '\\') {
                fim.append(letra);
            }
            i++;
        }
        if (i > inicio) {
            esperados.add(new Marca(fim.toString(), comTabs));
        }
        return Math.min(i, texto.length());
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
