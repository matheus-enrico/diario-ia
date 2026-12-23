package com.exemplo.app.service.comando;

/** Uma palavra de um comando, como foi escrita. Com aspas ou {@code $(...)} nela, nunca é lida como comando. */
record Palavra(int inicio, String texto, boolean entreAspas) {

    boolean opcao() {
        return texto.startsWith("-");
    }
}
