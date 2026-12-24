package com.exemplo.app.repository;

import com.exemplo.app.model.AcaoGuardada;
import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.AvisoContado;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Tipo;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** O aviso e os detalhes dele saem da visão aviso_do_dia, com o mesmo filtro: assim não têm como discordar. */
@Repository
public class AvisoRepository {

    private final JdbcClient banco;

    public AvisoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    /** Um por projeto e tipo, do mais recente para o mais antigo. */
    public List<AvisoContado> avisos(Periodo periodo) {
        return banco.sql("""
                SELECT projeto, aviso, count(DISTINCT unidade) AS unidades, min(alvo) AS alvo, max(instante) AS ultimo,
                       min(situacao = 'falha') AS falhou
                FROM aviso_do_dia
                WHERE instante >= :inicio AND instante < :fim
                GROUP BY projeto, aviso
                ORDER BY ultimo DESC, projeto
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .query((linha, numero) -> new AvisoContado(linha.getLong("projeto"),
                        Aviso.valueOf(linha.getString("aviso").toUpperCase(Locale.ROOT)), linha.getInt("unidades"),
                        linha.getString("alvo"), Instant.ofEpochMilli(linha.getLong("ultimo")), linha.getBoolean("falhou")))
                .list();
    }

    /** As ações por trás de um aviso, em ordem de horário. */
    public List<AcaoGuardada> acoes(Periodo periodo, long projeto, Aviso aviso) {
        return banco.sql("""
                SELECT unidade, alvo, instante, tipo, detalhe, situacao
                FROM aviso_do_dia
                WHERE instante >= :inicio AND instante < :fim AND projeto = :projeto AND aviso = :aviso
                ORDER BY instante, codigo, alvo, unidade
                """)
                .param("inicio", periodo.inicio().toEpochMilli())
                .param("fim", periodo.fim().toEpochMilli())
                .param("projeto", projeto)
                .param("aviso", aviso.name().toLowerCase(Locale.ROOT))
                .query((linha, numero) -> new AcaoGuardada(linha.getString("unidade"), linha.getString("alvo"),
                        Instant.ofEpochMilli(linha.getLong("instante")),
                        Tipo.valueOf(linha.getString("tipo").toUpperCase(Locale.ROOT)), linha.getString("detalhe"),
                        Resultado.valueOf(linha.getString("situacao").toUpperCase(Locale.ROOT))))
                .list();
    }
}
