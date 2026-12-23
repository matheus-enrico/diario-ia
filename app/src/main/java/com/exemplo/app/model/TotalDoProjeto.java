package com.exemplo.app.model;

/** Quantas ações um projeto teve. A pasta já vem mascarada do banco, e vazia quando é desconhecida. */
public record TotalDoProjeto(String pasta, long acoes) {
}
