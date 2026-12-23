package com.exemplo.app.config;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.exemplo.app.TesteDoDiario;
import com.zaxxer.hikari.HikariDataSource;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

class ConexaoDasPaginasTests extends TesteDoDiario {

    @Autowired
    @Qualifier("leitura")
    JdbcClient paginas;

    @Autowired
    @Qualifier("bancoDeGravacao")
    HikariDataSource bancoDeGravacao;

    @Autowired
    @Qualifier("bancoDeLeitura")
    HikariDataSource bancoDeLeitura;

    @Test
    void conexaoDasPaginasNaoGrava() throws Exception {
        escreve("s1.jsonl", acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1"));
        rodada.executa();

        for (String comando : List.of("DELETE FROM acao", "UPDATE projeto SET pasta = 'x'", "DROP TABLE acao",
                "INSERT INTO projeto (chave, pasta) VALUES ('x', 'x')", "CREATE TABLE outra (id INTEGER)")) {
            assertThatThrownBy(() -> paginas.sql(comando).update()).as(comando)
                    .hasStackTraceContaining("readonly");
        }

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void bancosExigemChavesEstrangeirasESeparamUmaGravacaoDeCincoLeituras() {
        assertThat(banco.sql("PRAGMA foreign_keys").query(Integer.class).single()).isEqualTo(1);
        assertThat(paginas.sql("PRAGMA foreign_keys").query(Integer.class).single()).isEqualTo(1);
        assertThatThrownBy(() -> banco.sql(
                "INSERT INTO acao (codigo, sessao, instante, detalhe, saida_escondida) VALUES ('a1', 999999, 0, 'ls', 0)").update())
                .hasStackTraceContaining("FOREIGN KEY");
        assertThat(bancoDeGravacao.getMaximumPoolSize()).isEqualTo(1);
        assertThat(bancoDeLeitura.getMaximumPoolSize()).isEqualTo(5);
    }
}
