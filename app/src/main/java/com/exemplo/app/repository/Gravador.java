package com.exemplo.app.repository;

import com.exemplo.app.model.Identificador;
import com.exemplo.app.model.Lote;
import com.exemplo.app.model.Pasta;
import com.exemplo.app.model.PosicaoLida;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** A única classe que grava no banco. */
@Repository
public class Gravador {

    private final JdbcClient banco;

    public Gravador(@Qualifier("gravacao") JdbcClient banco) {
        this.banco = banco;
    }

    @Transactional
    public void grava(Lote lote) {
        for (Lote.Linha linha : lote.linhas()) {
            linha.pasta().ifPresentOrElse(pasta -> gravaSessao(linha, pasta), () -> gravaSessaoSemPasta(linha.sessao()));
            linha.usos().forEach(uso -> gravaAcao(uso.codigo(), linha));
        }
        gravaPosicao(lote.posicao());
    }

    /**
     * O projeto da sessão é o da linha mais antiga que tem pasta, e linha de subagente só vale se não houver outra. No
     * empate de horário vale a menor chave. Nada disso depende de qual linha foi lida primeiro.
     */
    private void gravaSessao(Lote.Linha linha, Pasta pasta) {
        banco.sql("INSERT INTO projeto (chave, pasta) VALUES (:chave, :pasta) ON CONFLICT (chave) DO NOTHING")
                .param("chave", pasta.chave().valor())
                .param("pasta", pasta.caminho().valor())
                .update();
        banco.sql("""
                INSERT INTO sessao (codigo, projeto, inicio, de_subagente)
                VALUES (:codigo, (SELECT id FROM projeto WHERE chave = :chave), :inicio, :subagente)
                ON CONFLICT (codigo) DO UPDATE
                SET projeto = excluded.projeto, inicio = excluded.inicio, de_subagente = excluded.de_subagente
                WHERE sessao.inicio IS NULL
                   OR (excluded.de_subagente, excluded.inicio, :chave)
                    < (sessao.de_subagente, sessao.inicio, (SELECT chave FROM projeto WHERE id = sessao.projeto))
                """)
                .param("codigo", linha.sessao().valor())
                .param("chave", pasta.chave().valor())
                .param("inicio", linha.instante().toEpochMilli())
                .param("subagente", linha.deSubagente() ? 1 : 0)
                .update();
    }

    private void gravaSessaoSemPasta(Identificador sessao) {
        banco.sql("""
                INSERT INTO sessao (codigo, projeto, inicio, de_subagente)
                VALUES (:codigo, (SELECT id FROM projeto WHERE pasta = ''), NULL, 0)
                ON CONFLICT (codigo) DO NOTHING
                """)
                .param("codigo", sessao.valor())
                .update();
    }

    private void gravaAcao(Identificador codigo, Lote.Linha linha) {
        banco.sql("""
                INSERT INTO acao (codigo, sessao, instante)
                VALUES (:codigo, (SELECT id FROM sessao WHERE codigo = :sessao), :instante)
                ON CONFLICT (codigo) DO NOTHING
                """)
                .param("codigo", codigo.valor())
                .param("sessao", linha.sessao().valor())
                .param("instante", linha.instante().toEpochMilli())
                .update();
    }

    private void gravaPosicao(PosicaoLida posicao) {
        banco.sql("""
                INSERT INTO arquivo_lido (chave, posicao, linhas, inicio_tamanho, inicio_resumo)
                VALUES (:chave, :posicao, :linhas, :tamanho, :resumo)
                ON CONFLICT (chave) DO UPDATE
                SET posicao = excluded.posicao, linhas = excluded.linhas,
                    inicio_tamanho = excluded.inicio_tamanho, inicio_resumo = excluded.inicio_resumo
                """)
                .param("chave", posicao.arquivo().valor())
                .param("posicao", posicao.posicao())
                .param("linhas", posicao.linhas())
                .param("tamanho", posicao.inicioTamanho())
                .param("resumo", posicao.inicioResumo().valor())
                .update();
    }
}
