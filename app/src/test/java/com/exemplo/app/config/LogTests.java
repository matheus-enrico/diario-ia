package com.exemplo.app.config;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.AppApplication;
import com.exemplo.app.Resposta;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** O programa em outro processo, com tudo em DEBUG: o que ele escreve é lido por inteiro, seja de quem for. */
class LogTests {

    private static final String DAQUI = "Host: localhost";

    @TempDir
    Path lugar;

    @Test
    void logNuncaTrazConteudoDoRegistro() throws Exception {
        String marca = "marca" + UUID.randomUUID().toString().replace("-", "");
        Path entrada = Files.createDirectories(lugar.resolve("projects"));
        Files.writeString(entrada.resolve("s1.jsonl"), String.join("\n",
                "isto nao e json " + marca,
                "{\"type\":\"assistant\",\"sessionId\":\"" + marca + " torta\"}",
                "{\"type\":\"" + marca + "\"}",
                acoes(marca, "/home/ana/" + marca, "2026-12-23T14:30:00.000Z", "toolu_" + marca),
                mensagem("user", marca, "/home/ana/" + marca, "2026-12-23T14:30:00.000Z", "u" + marca, "oi " + marca)) + "\n");
        Path saida = lugar.resolve("saida.log");
        int porta = portaLivre();

        Process programa = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), AppApplication.class.getName(),
                "--PASTA_ENTRADA=" + entrada, "--SQLITE_ARQUIVO=" + lugar.resolve("diario.db"), "--SERVER_PORT=" + porta,
                "--logging.level.root=DEBUG", "--logging.level.com.exemplo.app=DEBUG")
                .redirectErrorStream(true).redirectOutput(saida.toFile()).start();
        try {
            espera(saida, "http://localhost:" + porta);
            espera(saida, "arquivo s1.jsonl, linha 2");
            assertThat(pede(porta, "GET", "/")).isEqualTo(200);
            assertThat(pede(porta, "GET", "/?dia=2026-12-23")).isEqualTo(200);
            assertThat(pede(porta, "GET", "/?dia=" + marca)).isEqualTo(400);
            assertThat(pede(porta, "GET", "/detalhes?dia=2026-12-23&projeto=2&linha=outros")).isEqualTo(200);
            assertThat(pede(porta, "GET", "/detalhes?dia=2026-12-23&projeto=" + marca + "&linha=outros")).isEqualTo(404);
            assertThat(pede(porta, "GET", "/detalhes?dia=2026-12-23&projeto=2&linha=" + marca)).isEqualTo(404);
            assertThat(pede(porta, "GET", "/busca?texto=" + marca)).isEqualTo(200);
            assertThat(pede(porta, "GET", "/busca?texto=x&de=" + marca)).isEqualTo(400);
            assertThat(pede(porta, "GET", "/busca?texto=x&projeto=" + marca)).isEqualTo(404);
            assertThat(pede(porta, "GET", "/conversa?sessao=" + marca + "&mensagem=u" + marca + "&texto=" + marca)).isEqualTo(200);
            assertThat(pede(porta, "GET", "/conversa?sessao=" + marca + "&mensagem=" + marca)).isEqualTo(404);
            assertThat(pede(porta, "GET", "/" + marca)).isEqualTo(404);
            assertThat(pede(porta, "POST", "/?x=" + marca)).isEqualTo(405);
            assertThat(pede(porta, "GET", "/teste/quebrada?texto=" + marca)).isEqualTo(500);
            assertThat(pede(porta, "GET", "/teste/numero?numero=" + marca)).isEqualTo(400);
            assertThat(pede(porta, "GET", "/{" + marca)).isEqualTo(400);
            assertThat(Resposta.de(porta, "GET", "/", "Host: " + marca).codigo()).isEqualTo(403);
            assertThat(Resposta.de(porta, "GET", "/", DAQUI, "Origin: " + marca, "Cookie: x=" + marca).codigo())
                    .isEqualTo(403);
            assertThat(pede(porta, "GET", "/teste/thread?texto=" + marca)).isEqualTo(204);
            assertThat(pede(porta, "GET", "/teste/banco?texto=" + marca)).isEqualTo(204);
            Files.writeString(entrada.resolve("s2.jsonl"),
                    acoes("s2", "/home/ana/" + marca, "2026-12-23T14:30:00.000Z", "outra" + marca) + "\n");
            assertThat(pede(porta, "GET", "/teste/rodada")).isEqualTo(204);
        } finally {
            programa.destroy();
            assertThat(programa.waitFor(20, TimeUnit.SECONDS)).isTrue();
        }

        String log = Files.readString(saida);
        assertThat(log).doesNotContain(marca).doesNotContain("\tat ", "Caused by");
        // Sem estas linhas, a ausência da marca não provaria nada: quem a recebeu precisa ter escrito no log.
        for (String biblioteca : List.of("thymeleaf", "web.servlet", "apache.coyote", "catalina", "jdbc")) {
            assertThat(log).containsPattern("(?m)^.*" + biblioteca.replace(".", "\\.") + ".*mensagem de biblioteca omitida.*$");
        }
        assertThat(log).containsPattern("Uma thread parou.*java\\.lang\\.IllegalStateException em RotasDeTeste\\.java")
                .contains("s2.jsonl");
    }

    private static int pede(int porta, String metodo, String caminho) throws IOException {
        return Resposta.de(porta, metodo, caminho, DAQUI).codigo();
    }

    private static void espera(Path saida, String texto) throws IOException, InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(15));
        while (!Files.readString(saida).contains(texto)) {
            assertThat(Instant.now()).as("não apareceu no log: " + texto).isBefore(limite);
            Thread.sleep(50);
        }
    }

    private static int portaLivre() throws IOException {
        try (ServerSocket porta = new ServerSocket(0)) {
            return porta.getLocalPort();
        }
    }
}
