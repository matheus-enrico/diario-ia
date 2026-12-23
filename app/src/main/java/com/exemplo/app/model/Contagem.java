package com.exemplo.app.model;

/** Quantos arquivos, sites ou ações uma linha do resumo tem. Criados só existe em arquivos. */
public record Contagem(long projeto, Linha linha, int unidades, int criados) {
}
