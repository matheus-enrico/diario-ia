package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * As aspas abertas num ponto do texto. Anda só para a frente e vê cada letra uma vez. Conhece só as de fora: com
 * aspas dentro de aspas o texto já é difícil.
 *
 * <p>Nem toda aspa é do terminal: a de "don't" e a de {@code 5"} não abrem nada, e com elas no texto a leitura já não é certa.
 */
final class Aspas {

    static final int NENHUMA = -1;
    /** Como se escreve no terminal uma aspa simples dentro de aspas simples. */
    private static final String ESCAPADA = "'\\''";

    /** Colada depois de uma palavra ou de um número. Em {@code -d'x'} e {@code f'x'}, é aspa mesmo. */
    private static final Pattern SOLTA = Pattern.compile("(?:(?<=\\p{N})[\"']|(?<=\\p{L})'(?!\\\\''))"
            + "(?<!(?<!\\S)-[\\w-]{0,30}.)(?<!(?<![\\p{L}\\p{N}_])[bfruBFRU].)");

    private final String texto;
    private int posicao;
    private int abriu = NENHUMA;
    private boolean misturadas;
    private boolean duvidosas;
    private int procurada = NENHUMA;
    private int fechamento;

    Aspas(String texto) {
        this.texto = texto;
    }

    static boolean aspas(char letra) {
        return letra == '"' || letra == '\'' || letra == '`';
    }

    static boolean solta(String texto, int posicao) {
        return SOLTA.matcher(texto).region(posicao, texto.length()).useTransparentBounds(true).lookingAt();
    }

    /** Se fecha umas aspas simples no meio de uma palavra, como "don't": as que estavam abertas talvez não fossem do terminal. */
    static boolean noMeioDePalavra(String texto, int posicao) {
        return texto.charAt(posicao) == '\'' && posicao > 0 && posicao + 1 < texto.length()
                && Character.isLetter(texto.charAt(posicao - 1)) && Character.isLetter(texto.charAt(posicao + 1));
    }

    /** Em {@code $'it\'s'}, a barra vale também entre aspas simples. */
    static boolean comCifrao(String texto, int posicao) {
        return posicao > 0 && texto.charAt(posicao) == '\'' && texto.charAt(posicao - 1) == '$';
    }

    Aspas ate(int fim) {
        while (posicao < Math.min(fim, texto.length())) {
            boolean escapada = escapa(posicao, abriu);
            posicao += escapada ? 1 : 0;
            char letra = posicao < texto.length() ? texto.charAt(posicao) : '\n';
            if (aspas(letra)) {
                muda(escapada);
            } else if (letra == '(' && abriu >= 0 && texto.charAt(posicao - 1) == '$') {
                // Em "$(x "y")", o terminal conta as aspas de novo dentro dos parênteses.
                misturadas = true;
            }
            posicao++;
        }
        return this;
    }

    private void muda(boolean escapada) {
        if (abriu == NENHUMA) {
            boolean solta = !escapada && solta(texto, posicao);
            duvidosas |= solta || comCifrao(texto, posicao);
            abriu = escapada || solta ? NENHUMA : posicao;
        } else if (!escapada && acaba(posicao, abriu)) {
            duvidosas |= noMeioDePalavra(texto, posicao);
            abriu = NENHUMA;
        } else {
            misturadas = true;
            posicao += texto.startsWith(ESCAPADA, posicao) ? ESCAPADA.length() - 1 : 0;
        }
    }

    private boolean acaba(int i, int abertas) {
        return texto.charAt(i) == texto.charAt(abertas) && !texto.startsWith(ESCAPADA, i);
    }

    /** Entre aspas simples, a barra é uma letra comum. */
    private boolean escapa(int i, int abertas) {
        return texto.charAt(i) == '\\' && (abertas == NENHUMA || texto.charAt(abertas) != '\'');
    }

    /** Onde abriram as de fora. */
    int abriu() {
        return abriu;
    }

    /** Se até ali houve umas dentro das outras ou alguma que talvez não seja do terminal, ou se as últimas não fecharam. */
    boolean confusas() {
        return misturadas || duvidosas || abriu >= 0;
    }

    /** Se as aspas daquela posição fecham umas que já estavam abertas. Só vale num texto sem aspas confusas. */
    boolean fecha(int aspas) {
        return abriu >= 0 && texto.charAt(aspas) == texto.charAt(abriu);
    }

    /** Onde fecham as que abriram ali, ou {@link #NENHUMA}. Lê até lá: só serve a quem depois segue dali, sem voltar. */
    int fechamento(int abertas) {
        int i = abertas + 1;
        while (i < texto.length() && !acaba(i, abertas)) {
            i += texto.startsWith(ESCAPADA, i) ? ESCAPADA.length() : escapa(i, abertas) ? 2 : 1;
        }
        return i < texto.length() ? i : NENHUMA;
    }

    /** Onde fecham as de fora. Procura uma vez para cada uma que abre, por mais nomes que haja dentro dela. */
    int fechamentoDasDeFora() {
        if (procurada != abriu) {
            procurada = abriu;
            fechamento = fechamento(abriu);
        }
        return fechamento;
    }
}
