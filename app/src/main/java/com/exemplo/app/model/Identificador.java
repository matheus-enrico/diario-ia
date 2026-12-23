package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Código que o Claude Code dá a uma sessão, a uma ação ou a uma mensagem. */
public record Identificador(String valor) {

    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9_-]{1,100}");

    public Identificador {
        if (!aceita(valor)) {
            throw new IllegalArgumentException("Identificador fora do formato");
        }
    }

    public static boolean aceita(String valor) {
        return FORMATO.matcher(valor).matches();
    }
}
