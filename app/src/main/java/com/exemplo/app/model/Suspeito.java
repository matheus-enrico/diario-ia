package com.exemplo.app.model;

/** Algo que uma ação tocou e que pode virar aviso, ainda sem esconder nada: o caminho apagado, o pacote ou o arquivo lido. */
public record Suspeito(Aviso aviso, TextoMontado alvo) {
}
