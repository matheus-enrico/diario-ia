package com.exemplo.app.model;

/** Até onde um arquivo foi lido, e o resumo do começo dele, que denuncia a troca do arquivo por outro. */
public record PosicaoLida(Chave arquivo, long posicao, long linhas, int inicioTamanho, Chave inicioResumo) {

    public static PosicaoLida inicio(Chave arquivo) {
        return new PosicaoLida(arquivo, 0, 0, 0, Chave.de(new byte[0]));
    }
}
