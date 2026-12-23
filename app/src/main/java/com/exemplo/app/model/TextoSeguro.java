package com.exemplo.app.model;

/** Texto que já passou pela {@link Mascara}, a única que consegue criar um. */
public final class TextoSeguro {

    private final String valor;

    TextoSeguro(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }
}
