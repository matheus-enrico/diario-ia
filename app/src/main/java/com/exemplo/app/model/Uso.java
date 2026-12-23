package com.exemplo.app.model;

/** Uma ação da IA, como aparece no registro. O detalhe é o comando, o caminho, o site ou o nome da ferramenta. */
public record Uso(Identificador codigo, Tipo tipo, TextoCru detalhe) {
}
