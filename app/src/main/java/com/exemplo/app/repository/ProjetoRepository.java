package com.exemplo.app.repository;

import com.exemplo.app.model.TotalDoProjeto;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProjetoRepository {

    private final JdbcClient banco;

    public ProjetoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    /** Só os projetos com alguma ação, em ordem do que teve a mais recente. */
    public List<TotalDoProjeto> totais() {
        return banco.sql("""
                SELECT projeto.pasta, count(*) AS acoes
                FROM acao
                JOIN sessao ON sessao.id = acao.sessao
                JOIN projeto ON projeto.id = sessao.projeto
                GROUP BY projeto.id
                ORDER BY max(acao.instante) DESC, projeto.pasta, projeto.chave
                """)
                .query((linha, numero) -> new TotalDoProjeto(linha.getString("pasta"), linha.getLong("acoes")))
                .list();
    }
}
