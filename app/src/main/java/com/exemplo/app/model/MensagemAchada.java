package com.exemplo.app.model;

import java.time.Instant;

/**
 * Uma mensagem que a busca achou.
 *
 * @param trecho o pedaço do texto em volta das palavras, com as marcas pedidas em volta de cada uma
 * @param total quantas a busca achou ao todo
 */
public record MensagemAchada(String codigo, String sessao, long projeto, Instant instante, Autor autor, String trecho,
        int total) {
}
