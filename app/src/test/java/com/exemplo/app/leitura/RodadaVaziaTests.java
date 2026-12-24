package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RodadaVaziaTests extends TesteDoDiario {

    private static final int ARQUIVOS = 500;

    @Test
    void rodadaVaziaEBarata() throws Exception {
        for (int i = 0; i < ARQUIVOS; i++) {
            escreve("p" + i % 10 + "/s" + i + ".jsonl", acoes("s" + i, "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_" + i));
        }
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 500 ações");

        Instant comeco = Instant.now();
        rodada.executa();

        assertThat(Duration.between(comeco, Instant.now())).isLessThan(Duration.ofSeconds(1));
        assertThat(projetosNaPagina()).containsExactly("loja-api 500 ações");
    }
}
