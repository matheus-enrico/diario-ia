package com.exemplo.app.model;

/** Algo que uma ação tocou e que pode virar aviso, ainda sem esconder nada: o caminho apagado ou o arquivo lido. */
public record Suspeito(Aviso aviso, TextoMontado alvo) {
}
