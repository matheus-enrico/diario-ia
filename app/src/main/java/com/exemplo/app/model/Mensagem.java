package com.exemplo.app.model;

/** Uma mensagem pronta para guardar, já sem segredo. */
public record Mensagem(Identificador codigo, Autor autor, TextoSeguro texto) {

    public static Mensagem de(Fala fala) {
        return new Mensagem(fala.codigo(), fala.autor(), TextoSeguro.de(fala.texto()));
    }
}
