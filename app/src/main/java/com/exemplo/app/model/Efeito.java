package com.exemplo.app.model;

import java.util.Locale;

/** Uma das coisas que uma ação fez. A chave é nula quando não há arquivo nem site: aí o que conta é a ação. */
public record Efeito(Tipo tipo, Chave chave, TextoSeguro alvo) {

    static Efeito semAlvo(Tipo tipo) {
        return new Efeito(tipo, null, null);
    }

    static Efeito site(String servidor, TextoSeguro alvo) {
        return new Efeito(Tipo.ACESSOU_SITE, Chave.de(new TextoCru(servidor.toLowerCase(Locale.ROOT))), alvo);
    }
}
