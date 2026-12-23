package com.exemplo.app.model;

/** O que o registro conta do fim de uma ação, que pode ser lido antes dela. */
public record Retorno(Identificador acao, Resultado resultado, boolean criou) {
}
