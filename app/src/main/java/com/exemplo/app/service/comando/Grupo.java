package com.exemplo.app.service.comando;

/**
 * Acha onde fecha o que abre com aspas, {@code $(}, {@code (} ou crase, com o que houver dentro: outras aspas, outros
 * parênteses, heredoc e comentário. Sem fechamento, vai até o fim do texto.
 */
final class Grupo {

    /** Dentro de {@code ((...))}, em que {@code <<} é conta, e não heredoc. */
    private static final char CONTA = '#';
    private static final String ANTES_DE_COMENTARIO = " \t\r\n;(|&)";

    private final String texto;
    private final Heredocs heredocs;
    /** O que está aberto, do mais de fora ao mais de dentro. */
    private final StringBuilder abertos = new StringBuilder();
    private int i;

    private Grupo(String texto, int abertura, Heredocs heredocs) {
        this.texto = texto;
        this.heredocs = heredocs;
        this.i = abertura;
    }

    /** A posição logo depois do fechamento do que abre ali. */
    static int fim(String texto, int abertura, Heredocs heredocs) {
        if (texto.charAt(abertura) == '\'') {
            boolean comEscape = abertura > 0 && texto.charAt(abertura - 1) == '$';
            return fimDasSimples(texto, abertura, comEscape);
        }
        Grupo grupo = new Grupo(texto, abertura, heredocs);
        grupo.comum(texto.charAt(abertura));
        while (!grupo.abertos.isEmpty() && grupo.i < texto.length()) {
            grupo.passo(texto.charAt(grupo.i));
        }
        return Math.min(grupo.i, texto.length());
    }

    private static int fimDasSimples(String texto, int abertura, boolean comEscape) {
        int i = abertura + 1;
        while (i < texto.length() && texto.charAt(i) != '\'') {
            i += comEscape && texto.charAt(i) == '\\' ? 2 : 1;
        }
        return Math.min(i + 1, texto.length());
    }

    private void passo(char letra) {
        char dono = abertos.charAt(abertos.length() - 1);
        if (dono == CONTA) {
            conta(letra);
        } else if (letra == '\\') {
            i += 2;
        } else if (letra == dono) {
            fecha();
        } else if (dono == '"') {
            entreAspas(letra);
        } else if (dono == '`') {
            i++;
        } else {
            comum(letra);
        }
    }

    private void conta(char letra) {
        if (letra == '(') {
            abre(CONTA);
        } else if (letra == ')') {
            fecha();
        } else {
            i++;
        }
    }

    private void entreAspas(char letra) {
        if (letra == '`') {
            abre('`');
        } else if (letra == '$' && texto.startsWith("(", i + 1)) {
            i++;
            parenteses();
        } else {
            i++;
        }
    }

    /** Fora de aspas, como num comando de fora. */
    private void comum(char letra) {
        switch (letra) {
            case '"', '`' -> abre(letra);
            case '(' -> parenteses();
            case '\'' -> i = fimDasSimples(texto, i, i > 0 && texto.charAt(i - 1) == '$');
            case '\n' -> i = heredocs.pula(i + 1);
            case '#' -> i = comentario(texto, i);
            case '<' -> {
                if (texto.startsWith("<<<", i)) {
                    i += 3;
                } else {
                    i = texto.startsWith("<<", i) ? heredocs.anota(i + 2) : i + 1;
                }
            }
            default -> i++;
        }
    }

    /** Onde acaba o comentário que começa ali. Um "#" no meio de uma palavra não começa nenhum. */
    static int comentario(String texto, int cerquilha) {
        if (cerquilha > 0 && ANTES_DE_COMENTARIO.indexOf(texto.charAt(cerquilha - 1)) < 0) {
            return cerquilha + 1;
        }
        int fim = texto.indexOf('\n', cerquilha);
        return fim < 0 ? texto.length() : fim;
    }

    private void parenteses() {
        if (texto.startsWith("((", i)) {
            abre(CONTA);
            abre(CONTA);
        } else {
            abre(')');
        }
    }

    private void abre(char dono) {
        abertos.append(dono);
        i++;
    }

    private void fecha() {
        abertos.setLength(abertos.length() - 1);
        i++;
    }
}
