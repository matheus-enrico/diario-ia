package com.exemplo.app.model;

/**
 * As aspas abertas num ponto do texto. Anda só para a frente e vê cada letra uma vez. Conhece as de fora e, dentro delas, mais
 * umas: com aspas dentro de aspas o texto já é difícil, e só falta saber se há mesmo um valor ali.
 */
final class Aspas {

    static final int NENHUMA = -1;
    /** Como se escreve no terminal uma aspa simples dentro de aspas simples. */
    private static final String ESCAPADA = "'\\''";

    private final String texto;
    private int posicao;
    private int abriu = NENHUMA;
    private char dentro;
    private boolean misturadas;
    private int procurada = NENHUMA;
    private int fechamento;

    Aspas(String texto) {
        this.texto = texto;
    }

    static boolean aspas(char letra) {
        return letra == '"' || letra == '\'' || letra == '`';
    }

    Aspas ate(int fim) {
        while (posicao < Math.min(fim, texto.length())) {
            boolean escapada = escapa(posicao, abriu);
            posicao += escapada ? 1 : 0;
            char letra = posicao < texto.length() ? texto.charAt(posicao) : '\n';
            if (aspas(letra)) {
                muda(letra, escapada);
            } else if (letra == '(' && abriu >= 0 && texto.charAt(posicao - 1) == '$') {
                // Em "$(x "y")", o terminal conta as aspas de novo dentro dos parênteses.
                misturadas = true;
            }
            posicao++;
        }
        return this;
    }

    private void muda(char letra, boolean escapada) {
        if (abriu == NENHUMA) {
            abriu = escapada ? NENHUMA : posicao;
        } else if (!escapada && acaba(posicao, abriu)) {
            abriu = NENHUMA;
            dentro = 0;
        } else {
            misturadas = true;
            mudaDentro(letra);
        }
    }

    private void mudaDentro(char letra) {
        posicao += texto.startsWith(ESCAPADA, posicao) ? ESCAPADA.length() - 1 : 0;
        if (dentro == 0) {
            dentro = letra;
        } else if (dentro == letra) {
            dentro = 0;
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

    /** Se até ali houve umas dentro das outras, ou se as últimas ainda não fecharam. */
    boolean confusas() {
        return misturadas || abriu >= 0;
    }

    /** Se as aspas daquela posição fecham umas que já estavam abertas. */
    boolean fecha(int aspas) {
        char letra = texto.charAt(aspas);
        return abriu >= 0 && (letra == dentro || letra == texto.charAt(abriu) && !escapa(aspas - 1, abriu));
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
