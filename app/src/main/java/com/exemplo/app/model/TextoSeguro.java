package com.exemplo.app.model;

/** Texto sem segredo, o único que o banco aceita. O construtor é fechado: não há como criar um sem passar pela {@link Mascara}. */
public final class TextoSeguro {

    private final String valor;

    private TextoSeguro(String valor) {
        this.valor = valor;
    }

    public static TextoSeguro de(TextoCru texto) {
        return new TextoSeguro(Mascara.esconde(texto.valor(), false));
    }

    /** Num caminho, a barra encerra o segredo: o que vem depois é o nome de outra pasta. */
    public static TextoSeguro deCaminho(TextoCru caminho) {
        return new TextoSeguro(Mascara.esconde(caminho.valor(), true));
    }

    public String valor() {
        return valor;
    }
}
