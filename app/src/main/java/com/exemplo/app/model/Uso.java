package com.exemplo.app.model;

/** Uma ação da IA, como aparece no registro. O detalhe é o comando, o caminho ou o nome da ferramenta. */
public record Uso(Identificador codigo, TextoCru detalhe) {
}
