package com.exemplo.app.config;

import com.exemplo.app.client.claudecode.PastaDeRegistros;
import com.exemplo.app.service.leitura.Rodada;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
class LeituraConfig {

    @Bean
    PastaDeRegistros pastaDeRegistros(@Value("${diario.entrada}") String pasta) {
        return new PastaDeRegistros(Path.of(pasta));
    }

    /** Desligada nos testes que precisam decidir a hora de cada rodada. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "diario.rodada-automatica", matchIfMissing = true)
    static class Agenda {

        private final Rodada rodada;

        Agenda(Rodada rodada) {
            this.rodada = rodada;
        }

        @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.SECONDS)
        void acorda() {
            rodada.executa();
        }
    }
}
