package com.exemplo.app.config;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.AppApplication;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Sobe o programa como ele roda de verdade, com porta e rodada automática. */
class ConfiguracaoTests {

    @TempDir
    Path lugar;

    @Test
    void usaAPastaOBancoEAPortaPedidosEReiniciarNaoDuplicaNemPerde() throws Exception {
        Path entrada = Files.createDirectories(lugar.resolve("registros"));
        Path banco = lugar.resolve("pasta nova/meu.db");
        int porta = portaLivre();
        Path registro = entrada.resolve("s1.jsonl");
        Files.writeString(registro, acao("toolu_1") + "\n");

        try (ConfigurableApplicationContext programa = sobe(entrada, banco, porta)) {
            assertThat(paginaCom(porta, "1 ação")).contains("loja-api");
        }
        assertThat(banco).isRegularFile();

        Files.writeString(registro, acao("toolu_1") + "\n" + acao("toolu_2") + "\n");
        try (ConfigurableApplicationContext programa = sobe(entrada, banco, porta)) {
            assertThat(paginaCom(porta, "2 ações")).contains("loja-api");
        }

        Files.delete(registro);
        try (ConfigurableApplicationContext programa = sobe(entrada, banco, porta)) {
            assertThat(paginaCom(porta, "2 ações")).contains("loja-api");
        }
    }

    private static ConfigurableApplicationContext sobe(Path entrada, Path banco, int porta) {
        return SpringApplication.run(AppApplication.class, "--PASTA_ENTRADA=" + entrada, "--SQLITE_ARQUIVO=" + banco,
                "--SERVER_PORT=" + porta);
    }

    private static String acao(String codigo) {
        return acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", codigo);
    }

    private static int portaLivre() throws IOException {
        try (ServerSocket porta = new ServerSocket(0)) {
            return porta.getLocalPort();
        }
    }

    /** A primeira rodada começa junto com o programa: espera até ela aparecer na página. */
    private static String paginaCom(int porta, String texto) throws IOException, InterruptedException {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + "/")).build();
        try (HttpClient cliente = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            Instant limite = Instant.now().plus(Duration.ofSeconds(15));
            String pagina;
            do {
                pagina = cliente.send(pedido, HttpResponse.BodyHandlers.ofString()).body();
                if (pagina.contains(texto)) {
                    return pagina;
                }
                Thread.sleep(50);
            } while (Instant.now().isBefore(limite));
            return pagina;
        }
    }
}
