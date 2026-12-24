package com.exemplo.app.repository;

import com.exemplo.app.model.Chave;
import com.exemplo.app.model.PosicaoLida;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PosicaoRepository {

    private final JdbcClient banco;

    public PosicaoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    /** Arquivo nunca lido começa do zero. */
    public PosicaoLida de(Chave arquivo) {
        return banco.sql("SELECT posicao, linhas, inicio_tamanho, inicio_resumo FROM arquivo_lido WHERE chave = :chave")
                .param("chave", arquivo.valor())
                .query((linha, numero) -> new PosicaoLida(arquivo, linha.getLong("posicao"), linha.getLong("linhas"),
                        linha.getInt("inicio_tamanho"), new Chave(linha.getString("inicio_resumo"))))
                .optional()
                .orElseGet(() -> PosicaoLida.inicio(arquivo));
    }
}
