package com.exemplo.app.model;

import java.util.List;

/** Linhas inteiras lidas de uma vez, e a posição logo depois delas. */
public record Trecho(List<LinhaLida> linhas, PosicaoLida posicao) {
}
