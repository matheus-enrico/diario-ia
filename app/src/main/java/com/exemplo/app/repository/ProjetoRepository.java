package com.exemplo.app.repository;

import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Projeto;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProjetoRepository {

    private final JdbcClient banco;

    public ProjetoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    public Optional<Projeto> por(long id) {
        return banco.sql("SELECT id, pasta FROM projeto WHERE id = :id").param("id", id)
                .query(ProjetoRepository::projeto).optional();
    }

    /** Os que tiveram alguma ação no período, em ordem do que teve a mais recente. Os que só tiveram recusadas vêm por último. */
    public List<Projeto> comAcoes(Periodo periodo) {
        return banco.sql("""
                SELECT projeto.id, projeto.pasta
                FROM acao
                JOIN sessao ON sessao.id = acao.sessao
                JOIN projeto ON projeto.id = sessao.projeto
                LEFT JOIN resultado ON resultado.acao = acao.codigo
                WHERE acao.instante >= :inicio AND acao.instante < :fim
                GROUP BY projeto.id
                ORDER BY max(CASE WHEN resultado.situacao IS NOT 'nao_executada' THEN acao.instante END) DESC NULLS LAST,
                         max(acao.instante) DESC, projeto.pasta, projeto.chave
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .query(ProjetoRepository::projeto).list();
    }

    public Projeto daSessao(String codigo) {
        return banco.sql("""
                SELECT projeto.id, projeto.pasta FROM sessao JOIN projeto ON projeto.id = sessao.projeto
                WHERE sessao.codigo = :codigo
                """).param("codigo", codigo).query(ProjetoRepository::projeto).single();
    }

    /** Os que são de alguma sessão, em ordem alfabética do caminho. */
    public List<Projeto> todos() {
        return banco.sql("SELECT id, pasta FROM projeto WHERE id IN (SELECT projeto FROM sessao) ORDER BY pasta, chave")
                .query(ProjetoRepository::projeto).list();
    }

    private static Projeto projeto(ResultSet linha, int numero) throws SQLException {
        return new Projeto(linha.getLong("id"), linha.getString("pasta"));
    }
}
