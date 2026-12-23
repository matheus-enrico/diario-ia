package com.exemplo.app.repository;

import com.exemplo.app.model.AcaoGuardada;
import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Linha;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.SiteAcessado;
import com.exemplo.app.model.Tipo;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** O resumo e os detalhes saem da visão linha_do_dia, só do que é contado: assim não têm como discordar. */
@Repository
public class ResumoRepository {

    private final JdbcClient banco;

    public ResumoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    public List<Contagem> contagens(Periodo periodo) {
        return banco.sql("""
                SELECT projeto, linha, count(DISTINCT unidade) AS unidades,
                       count(DISTINCT CASE tipo WHEN 'criou' THEN unidade END) AS criados,
                       count(DISTINCT CASE situacao WHEN 'falha' THEN unidade END) AS falharam,
                       count(DISTINCT CASE situacao WHEN 'sucesso' THEN unidade END) AS passaram
                FROM linha_do_dia
                WHERE instante >= :inicio AND instante < :fim AND grupo = 'contada'
                GROUP BY projeto, linha
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .query((linha, numero) -> new Contagem(linha.getLong("projeto"), valor(Linha.class, linha.getString("linha")),
                        linha.getInt("unidades"), linha.getInt("criados"), linha.getInt("falharam"),
                        linha.getInt("passaram")))
                .list();
    }

    /** O que as ações do período fizeram, contando ou não no resumo. As recusadas não fizeram nada. */
    public Set<Tipo> tipos(Periodo periodo) {
        return banco.sql("""
                SELECT DISTINCT efeito.tipo
                FROM acao
                JOIN efeito ON efeito.acao = acao.id
                LEFT JOIN resultado ON resultado.acao = acao.codigo
                WHERE acao.instante >= :inicio AND acao.instante < :fim AND resultado.situacao IS NOT 'nao_executada'
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .query((linha, numero) -> valor(Tipo.class, linha.getString("tipo")))
                .set();
    }

    /** Cada site uma vez por projeto, na ordem do primeiro acesso. */
    public List<SiteAcessado> sites(Periodo periodo) {
        return banco.sql("""
                SELECT projeto, alvo
                FROM linha_do_dia
                WHERE instante >= :inicio AND instante < :fim AND grupo = 'contada' AND linha = 'sites'
                GROUP BY projeto, unidade
                ORDER BY min(instante), alvo
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .query((linha, numero) -> new SiteAcessado(linha.getLong("projeto"), linha.getString("alvo")))
                .list();
    }

    /** As ações de uma linha do resumo, em ordem de horário. No empate, a ordem não depende de qual foi lida primeiro. */
    public List<AcaoGuardada> acoes(Periodo periodo, long projeto, Linha linhaDoResumo) {
        return banco.sql("""
                SELECT unidade, alvo, instante, tipo, detalhe, situacao
                FROM linha_do_dia
                WHERE instante >= :inicio AND instante < :fim AND grupo = 'contada'
                  AND projeto = :projeto AND linha = :linha
                ORDER BY instante, codigo
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .param("projeto", projeto)
                .param("linha", linhaDoResumo.name().toLowerCase(Locale.ROOT))
                .query((linha, numero) -> new AcaoGuardada(linha.getString("unidade"), linha.getString("alvo"),
                        Instant.ofEpochMilli(linha.getLong("instante")), valor(Tipo.class, linha.getString("tipo")),
                        linha.getString("detalhe"), valor(Resultado.class, linha.getString("situacao"))))
                .list();
    }

    private static <E extends Enum<E>> E valor(Class<E> tipo, String nome) {
        return Enum.valueOf(tipo, nome.toUpperCase(Locale.ROOT));
    }
}
