package com.exemplo.app.model;

import java.util.regex.Pattern;

/** As letras de um texto e as aspas dele. Fora do texto, toda letra é uma quebra de linha. */
final class Letras {

    private static final Pattern ESPACOS = Pattern.compile("(?:[ \\t]|\\\\++\\r?+\\n)*+");

    private final String texto;

    Letras(String texto) {
        this.texto = texto;
    }

    String texto() {
        return texto;
    }

    int tamanho() {
        return texto.length();
    }

    char letra(int posicao) {
        return posicao >= 0 && posicao < texto.length() ? texto.charAt(posicao) : '\n';
    }

    boolean espaco(int posicao) {
        return Character.isWhitespace(letra(posicao));
    }

    boolean letraOuNumero(int posicao) {
        return Character.isLetterOrDigit(letra(posicao));
    }

    boolean comeca(Pattern padrao, int inicio) {
        return fim(padrao, inicio) >= 0;
    }

    /** Onde termina o que o padrão aceita a partir dali, ou -1 se não aceita nada. Antes do texto não há nada. */
    int fim(Pattern padrao, int inicio) {
        if (inicio < 0) {
            return -1;
        }
        var achado = padrao.matcher(texto).region(Math.min(inicio, texto.length()), texto.length()).useTransparentBounds(true)
                .useAnchoringBounds(false);
        return achado.lookingAt() ? achado.end() : -1;
    }

    /** Pula espaços, sem passar da linha, e a quebra que o terminal ignora, com barra antes. */
    int espacos(int inicio) {
        return fim(ESPACOS, inicio);
    }

    int espacosAntes(int posicao) {
        int i = posicao;
        while (letra(i - 1) == ' ' || letra(i - 1) == '\t') {
            i--;
        }
        return i;
    }

    int barras(int inicio) {
        int i = inicio;
        while (letra(i) == '\\') {
            i++;
        }
        return i - inicio;
    }

    /** As aspas que começam na posição, com ou sem barras antes, ou nulo. */
    Aspa aspa(int inicio) {
        int barras = barras(inicio);
        char letra = letra(inicio + barras);
        return Aspa.aspas(letra) ? aspa(inicio + barras, barras) : null;
    }

    /** As próximas aspas, ou nulo. As barras são lidas em grupo, para não perder a conta. */
    Aspa proximaAspa(int inicio) {
        int i = inicio;
        while (i < tamanho()) {
            char letra = letra(i);
            if (Aspa.aspas(letra)) {
                return aspa(i);
            }
            if (letra == '\\') {
                Aspa comBarra = aspa(i);
                if (comBarra != null) {
                    return comBarra;
                }
                i += barras(i);
            } else {
                i++;
            }
        }
        return null;
    }

    /** As aspas que terminam logo antes da posição, ou nulo. */
    Aspa aspaAntes(int posicao) {
        if (!Aspa.aspas(letra(posicao - 1))) {
            return null;
        }
        return aspa(posicao - 1, barrasAntes(posicao - 1));
    }

    int barrasAntes(int posicao) {
        int i = posicao;
        while (letra(i - 1) == '\\') {
            i--;
        }
        return posicao - i;
    }

    /** Barras aos pares são letras. Cada nível de aspas dobra as barras e põe mais uma: 0, 1, 3, 7. */
    private Aspa aspa(int posicao, int barras) {
        int nivel = Integer.numberOfTrailingZeros(~barras);
        return new Aspa(posicao - ((1 << nivel) - 1), posicao, texto.charAt(posicao), nivel);
    }

    int fimDaLinha(int inicio) {
        int fim = texto.indexOf('\n', inicio);
        return fim < 0 ? texto.length() : fim;
    }

    boolean mesmaLinha(int inicio, int fim) {
        return texto.indexOf('\n', inicio, fim) < 0;
    }
}
