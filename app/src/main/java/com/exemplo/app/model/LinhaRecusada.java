package com.exemplo.app.model;

/** O banco recusou uma linha pelo que ela traz. Tentar de novo não adianta: as outras linhas seguem sem ela. */
public class LinhaRecusada extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public LinhaRecusada(Throwable causa) {
        super("linha recusada pelo banco", causa);
    }
}
