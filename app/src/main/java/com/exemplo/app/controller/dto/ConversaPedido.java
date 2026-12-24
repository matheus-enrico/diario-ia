package com.exemplo.app.controller.dto;

/** Qual mensagem abrir, e quantas mostrar antes e depois dela. */
public record ConversaPedido(String sessao, String mensagem, int antes, int depois) {

    public static final int DE_CADA_VEZ = 10;

    static ConversaPedido em(String sessao, String mensagem) {
        return new ConversaPedido(sessao, mensagem, DE_CADA_VEZ, DE_CADA_VEZ);
    }

    ConversaPedido comMaisAntes() {
        return new ConversaPedido(sessao, mensagem, antes + DE_CADA_VEZ, depois);
    }

    ConversaPedido comMaisDepois() {
        return new ConversaPedido(sessao, mensagem, antes, depois + DE_CADA_VEZ);
    }
}
