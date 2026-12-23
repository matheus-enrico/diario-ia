package com.exemplo.app.config;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.exemplo.app.TesteDoDiario;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

class ConexaoDasPaginasTests extends TesteDoDiario {

    @Autowired
    @Qualifier("leitura")
    JdbcClient paginas;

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
}
