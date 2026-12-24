package com.exemplo.app.controller.mcp;

/** Quem chamou a ferramenta pode corrigir o pedido. A frase é nossa e diz como. */
class PedidoErrado extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String frase;

    PedidoErrado(String frase) {
        super(frase, null, false, false);
        this.frase = frase;
    }

    String frase() {
        return frase;
    }
}
