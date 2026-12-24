package com.exemplo.app.model;

/** O que uma edição tirou e pôs num arquivo. Quem grava o arquivo inteiro não diz o que havia antes: aí ele é vazio. */
public record Mudanca(TextoCru antes, TextoCru depois) {
}
