package com.exemplo.app.repository;

import com.exemplo.app.model.Autor;
import com.exemplo.app.model.MensagemAchada;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** As mensagens guardadas e a busca nelas. */
@Repository
public class MensagemRepository {

    private final JdbcClient banco;

    public MensagemRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    /** O que procurar. Projeto, início e fim nulos não filtram; o fim fica de fora. */
    public record Filtro(String consulta, Long projeto, Instant inicio, Instant fim) {
    }

    /** O que o trecho põe em volta de cada palavra achada. */
    public record Marcas(String abre, String fecha) {
    }

    /**
     * As mais parecidas primeiro e, no empate, as mais novas.
     *
     * <p>A nota é calculada antes de contar e cortar, porque bm25 não funciona junto da contagem. O trecho, caro, só é
     * pedido para as que sobram.
     */
    public List<MensagemAchada> busca(Filtro filtro, Marcas marcas, int quantas, long pular) {
        return banco.sql("""
                WITH achada AS MATERIALIZED (
                    SELECT mensagem.id, mensagem.codigo, mensagem.instante, mensagem.autor, sessao.codigo AS sessao,
                           sessao.projeto, bm25(mensagem_busca) AS nota
                    FROM mensagem_busca
                    JOIN mensagem ON mensagem.id = mensagem_busca.rowid
                    JOIN sessao ON sessao.id = mensagem.sessao
                    WHERE mensagem_busca MATCH :consulta
                      AND (:projeto IS NULL OR sessao.projeto = :projeto)
                      AND (:inicio IS NULL OR mensagem.instante >= :inicio)
                      AND (:fim IS NULL OR mensagem.instante < :fim)
                ), da_pagina AS MATERIALIZED (
                    SELECT *, count(*) OVER () AS total
                    FROM achada
                    ORDER BY nota, instante DESC, codigo
                    LIMIT :quantas OFFSET :pular
                )
                SELECT da_pagina.*, snippet(mensagem_busca, 0, :abre, :fecha, '…', 30) AS trecho
                FROM da_pagina
                CROSS JOIN mensagem_busca ON mensagem_busca.rowid = da_pagina.id
                WHERE mensagem_busca MATCH :consulta
                ORDER BY da_pagina.nota, da_pagina.instante DESC, da_pagina.codigo
                """)
                .param("consulta", filtro.consulta())
                .param("projeto", filtro.projeto())
                .param("inicio", milissegundos(filtro.inicio()))
                .param("fim", milissegundos(filtro.fim()))
                .param("abre", marcas.abre())
                .param("fecha", marcas.fecha())
                .param("quantas", quantas)
                .param("pular", pular)
                .query((linha, numero) -> new MensagemAchada(linha.getString("codigo"), linha.getString("sessao"),
                        linha.getLong("projeto"), Instant.ofEpochMilli(linha.getLong("instante")),
                        autor(linha.getString("autor")), linha.getString("trecho"), linha.getInt("total")))
                .list();
    }

    private static Long milissegundos(Instant instante) {
        return instante == null ? null : instante.toEpochMilli();
    }

    private static Autor autor(String nome) {
        return Autor.valueOf(nome.toUpperCase(Locale.ROOT));
    }
}
