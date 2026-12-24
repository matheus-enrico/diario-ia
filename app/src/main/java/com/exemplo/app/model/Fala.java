package com.exemplo.app.model;

/** O que a pessoa ou a IA disse numa linha do registro, como veio dele. */
public record Fala(Identificador codigo, Autor autor, TextoCru texto) {
}
