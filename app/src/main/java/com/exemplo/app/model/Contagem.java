package com.exemplo.app.model;

/** Quantos arquivos, sites ou ações uma linha do resumo tem. Criados só faz sentido em arquivos. */
public record Contagem(long projeto, Linha linha, int unidades, int criados, int falharam, int passaram) {
}
