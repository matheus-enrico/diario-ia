package com.exemplo.app.model;

import java.util.regex.Pattern;

/** As letras de um texto e as aspas dele. Fora do texto, toda letra é uma quebra de linha. */
final class Letras {

    /** Aspas de qualquer tipo, para montar outros padrões. */
    static final String ASPAS = "(?:'\\\\++''|\\\\*+[\"'`])";
    private static final Pattern ESPACOS = Pattern.compile("(?:[ \\t]|\\\\++\\r?+\\n)*+");

    private final String texto;
    private int linhaDesde;
    private int linhaAte = -1;
    private int comecoVisto;
    private int comecoVistoAte;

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
        int posicao = inicio + barras(inicio);
        if (!Aspa.aspas(letra(posicao))) {
            return null;
        }
        // As barras antes de '\'' são do texto, porque ele está entre aspas simples.
        int ultima = posicao + barras(posicao + 1) + 2;
        boolean escapada = ultima > posicao + 2 && letra(posicao) == '\'' && letra(ultima - 1) == '\'' && letra(ultima) == '\'';
        return escapada ? new Aspa(posicao, ultima, Aspa.ESCAPADA, 1) : aspa(posicao, posicao - inicio);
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
        int barras = letra(posicao - 1) == '\'' && letra(posicao - 2) == '\'' ? barrasAntes(posicao - 2) : 0;
        if (barras > 0 && letra(posicao - 3 - barras) == '\'') {
            return new Aspa(posicao - 3 - barras, posicao - 1, Aspa.ESCAPADA, 1);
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

    /** Lembra a última linha: procurar o fim dela de novo a cada nome trava, se ela for muito comprida. */
    int fimDaLinha(int inicio) {
        if (inicio < linhaDesde || inicio > linhaAte) {
            int fim = texto.indexOf('\n', inicio);
            linhaDesde = inicio;
            linhaAte = fim < 0 ? texto.length() : fim;
        }
        return Math.max(inicio, linhaAte);
    }

    /** Também lembra a última: quem chama vai sempre para a frente. */
    int comecoDaLinha(int posicao) {
        if (posicao < comecoVistoAte) {
            comecoVisto = 0;
            comecoVistoAte = 0;
        }
        int i = posicao;
        while (i > comecoVistoAte && letra(i - 1) != '\n') {
            i--;
        }
        comecoVisto = i > comecoVistoAte ? i : comecoVisto;
        comecoVistoAte = posicao;
        return comecoVisto;
    }

    boolean mesmaLinha(int inicio, int fim) {
        return texto.indexOf('\n', inicio, fim) < 0;
    }
}
