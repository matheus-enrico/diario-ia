package com.exemplo.app.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Em que instantes há ações. */
@Repository
public class AcaoRepository {

    private final JdbcClient banco;

    public AcaoRepository(@Qualifier("leitura") JdbcClient banco) {
        this.banco = banco;
    }

    /** Vazio se o diário não tem nenhuma. */
    public Optional<Instant> ultima() {
        return banco.sql("SELECT instante FROM acao ORDER BY instante DESC LIMIT 1").query(Long.class).optional()
                .map(Instant::ofEpochMilli);
    }
}
