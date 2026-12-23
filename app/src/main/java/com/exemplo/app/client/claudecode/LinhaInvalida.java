package com.exemplo.app.client.claudecode;

/** Linha que não é JSON ou que não tem os campos esperados. Não diz o conteúdo. */
class LinhaInvalida extends Exception {

    private static final long serialVersionUID = 1L;

    LinhaInvalida() {
        super("linha sem o formato esperado");
    }

    LinhaInvalida(Throwable causa) {
        super("linha sem o formato esperado", causa);
    }
}
