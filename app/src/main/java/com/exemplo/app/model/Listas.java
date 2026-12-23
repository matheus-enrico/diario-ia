package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Descobre onde fecha a lista que é o valor de um nome: {@code "tokens": ["x", "y"]}. */
final class Listas {

    private static final Pattern LISTA_SEM_ASPAS = Pattern.compile("\\[[^\\[\\]\\n\"'`;&|]{0,1000}+](?![\\p{L}\\p{N}])");
    private static final Pattern LISTA = Pattern.compile("\\[(?:\\s*+(?:\\\\*+[\"'`]|[\\[{])|\\s*+\\n)");
    private static final int MAIS_LISTAS_SEM_FIM = 50;

    private final String texto;
    private final Valor valor;
    private int semFim;

    Listas(String texto, Valor valor) {
        this.texto = texto;
        this.valor = valor;
    }

    /**
     * A posição depois do colchete que fecha a lista, ou -1 se ali não começa uma. Sem ele, vale o primeiro da linha, e sem
     * nenhum, o fim do texto.
     */
    int fim(int inicio) {
        if (!LISTA.matcher(texto).region(inicio, texto.length()).lookingAt()) {
            Matcher simples = LISTA_SEM_ASPAS.matcher(texto).region(inicio, texto.length());
            return simples.lookingAt() ? simples.end() : -1;
        }
        // Cada lista sem fim é lida até o fim do texto: muitas assim só aparecem em texto feito para travar.
        if (semFim == MAIS_LISTAS_SEM_FIM) {
            return texto.length();
        }
        int fecha = colcheteQueFecha(inicio);
        if (fecha < 0) {
            semFim++;
            fecha = texto.indexOf(']', inicio, valor.fimDaLinha(inicio));
        }
        return fecha < 0 ? texto.length() : fecha + 1;
    }

    private int colcheteQueFecha(int inicio) {
        int abertos = 0;
        int i = inicio;
        while (i < texto.length()) {
            int barras = valor.barras(i);
            char letra = valor.letra(i + barras);
            i += barras;
            if (Valor.aspas(letra)) {
                int fecha = valor.fechamento(i + 1, letra, barras);
                if (fecha < 0) {
                    return -1;
                }
                i = fecha + valor.barras(fecha);
            } else if (letra == '[') {
                abertos++;
            } else if (letra == ']' && --abertos == 0) {
                return i;
            }
            i++;
        }
        return -1;
    }
}
