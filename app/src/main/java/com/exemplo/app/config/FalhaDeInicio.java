package com.exemplo.app.config;

/** Um motivo conhecido para o programa não ligar, com a frase que a pessoa vai ler. */
class FalhaDeInicio extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String frase;

    FalhaDeInicio(String frase) {
        this(frase, null);
    }

    FalhaDeInicio(String frase, Throwable causa) {
        super(frase, causa);
        this.frase = frase;
    }

    String frase() {
        return frase;
    }
}
