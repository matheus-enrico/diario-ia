package com.exemplo.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** O programa em outro processo, com pasta, banco e porta próprios, e tudo o que ele escreve guardado num arquivo. */
public final class ProgramaAvulso implements AutoCloseable {

    private final Path lugar;
    private final List<String> opcoes;
    private final int porta;
    private Process processo;

    private ProgramaAvulso(Path lugar, List<String> opcoes, int porta) {
        this.lugar = lugar;
        this.opcoes = opcoes;
        this.porta = porta;
    }

    /** Os registros são os da pasta "projects" deste lugar. */
    public static ProgramaAvulso em(Path lugar, String... opcoes) throws IOException, InterruptedException {
        ProgramaAvulso programa = new ProgramaAvulso(lugar, List.of(opcoes), portaLivre());
        programa.liga();
        return programa;
    }

    public int porta() {
        return porta;
    }

    /** Desliga e liga de novo, na mesma porta e com o mesmo banco. */
    public void reinicia() throws IOException, InterruptedException {
        close();
        liga();
    }

    private void liga() throws IOException, InterruptedException {
        List<String> comando = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), AppApplication.class.getName(),
                "--PASTA_ENTRADA=" + lugar.resolve("projects"), "--SQLITE_ARQUIVO=" + lugar.resolve("diario.db"),
                "--SERVER_PORT=" + porta));
        Collections.addAll(comando, opcoes.toArray(String[]::new));
        processo = new ProcessBuilder(comando).redirectErrorStream(true).redirectOutput(lugar.resolve("saida.log").toFile()).start();
        espera("http://localhost:" + porta);
    }

    public String saida() throws IOException {
        return Files.readString(lugar.resolve("saida.log"));
    }

    /** Até o programa escrever este texto. */
    public void espera(String texto) throws IOException, InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(15));
        while (!saida().contains(texto)) {
            assertThat(Instant.now()).as("não apareceu no log: " + texto).isBefore(limite);
            Thread.sleep(50);
        }
    }

    @Override
    public void close() throws InterruptedException {
        processo.destroy();
        assertThat(processo.waitFor(20, TimeUnit.SECONDS)).isTrue();
    }

    private static int portaLivre() throws IOException {
        try (ServerSocket porta = new ServerSocket(0)) {
            return porta.getLocalPort();
        }
    }
}
