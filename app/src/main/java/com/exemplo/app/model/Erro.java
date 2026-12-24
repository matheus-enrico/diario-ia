package com.exemplo.app.model;

import java.util.Arrays;

/** O que se pode dizer de um erro no log: a mensagem dele fica de fora, porque pode trazer conteúdo de registro. */
public final class Erro {

    private static final String NOSSO = "com.exemplo.app.";

    private Erro() {
    }

    public static String resumo(Throwable erro) {
        String onde = Arrays.stream(erro.getStackTrace())
                .filter(linha -> linha.getClassName().startsWith(NOSSO))
                .findFirst()
                .map(linha -> " em " + linha.getFileName() + ":" + linha.getLineNumber())
                .orElse("");
        return erro.getClass().getName() + onde;
    }
}
