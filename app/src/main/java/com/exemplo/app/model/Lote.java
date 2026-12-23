package com.exemplo.app.model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** O que se grava numa transação só: ou entra tudo, com a nova posição do arquivo, ou nada. */
public record Lote(List<Linha> linhas, PosicaoLida posicao) {

    public record Linha(long numero, Identificador sessao, Instant instante, boolean deSubagente,
            Optional<Pasta> pasta, List<Acao> acoes) {
    }

    public record Acao(Identificador codigo, TextoSeguro detalhe) {
    }
}
