package com.exemplo.app.model;

import java.time.Instant;

/** Uma mensagem como está no banco, já sem segredo. */
public record MensagemGuardada(String codigo, Instant instante, Autor autor, String texto) {
}
