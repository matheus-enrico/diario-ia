package com.exemplo.app.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest
class ConfiguracaoPadraoTests {

    @Autowired
    Environment configuracao;

    @Test
    void semConfigurarUsaAPastaDoClaudeCodeODiarioEAPorta8080() {
        String casa = System.getProperty("user.home");

        assertThat(configuracao.getProperty("diario.entrada")).isEqualTo(casa + "/.claude/projects");
        assertThat(configuracao.getProperty("diario.banco")).isEqualTo(casa + "/.diario/diario.db");
        assertThat(configuracao.getProperty("server.port")).isEqualTo("8080");
        assertThat(Path.of(casa, ".diario", "diario.db")).isRegularFile();
    }

    @Test
    void testesUsamCasaDeMentira() {
        assertThat(Path.of(System.getProperty("user.home"))).isEqualTo(Path.of("target", "casa").toAbsolutePath())
                .isNotEqualTo(Path.of(System.getenv("HOME")));
        assertThat(System.getenv()).doesNotContainKeys("PASTA_ENTRADA", "SQLITE_ARQUIVO", "SERVER_PORT");
    }
}
