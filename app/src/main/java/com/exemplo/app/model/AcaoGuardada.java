package com.exemplo.app.model;

import java.time.Instant;

/** Uma ação dentro de um item dos detalhes: a unidade é a mesma nas ações do mesmo arquivo ou site. */
public record AcaoGuardada(String unidade, String alvo, Instant instante, Tipo tipo, String detalhe, Resultado resultado) {
}
