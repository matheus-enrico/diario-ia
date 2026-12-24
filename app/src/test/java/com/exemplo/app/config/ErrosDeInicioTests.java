package com.exemplo.app.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.exemplo.app.AppApplication;
import com.sun.management.UnixOperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.logging.LoggingApplicationListener;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

/** O código de saída e o programa montado são conferidos em roteiros/erros_de_inicio.sh. */
@ExtendWith(OutputCaptureExtension.class)
class ErrosDeInicioTests {

    @TempDir
    Path lugar;

    @ParameterizedTest
    @ValueSource(strings = {"abc", "65536", "70000", "999999", "-1", "''", "   "})
    void portaInvalidaDizOQueUsar(String porta, CapturedOutput saida) {
        naoLiga(saida, "SERVER_PORT não é uma porta. Use um número de 0 a 65535, como 8080.", "--SERVER_PORT=" + porta);
        assertThat(lugar).isEmptyDirectory();
    }

    @ParameterizedTest
    @CsvSource({
        "PASTA_ENTRADA, '', está vazio",
        "PASTA_ENTRADA, '   ', está vazio",
        "SQLITE_ARQUIVO, '', está vazio",
        "SQLITE_ARQUIVO, '   ', está vazio"
    })
    void caminhoVazioDizQualConfiguracao(String variavel, String valor, String frase, CapturedOutput saida) {
        naoLiga(saida, variavel + " " + frase, "--" + variavel + "=" + valor);
    }

    @Test
    void caminhoImpossivelDizQualConfiguracao(CapturedOutput saida) {
        naoLiga(saida, "SQLITE_ARQUIVO não é um caminho", "--SQLITE_ARQUIVO=" + lugar + "/a\0b");
    }

    @Test
    void portaOcupadaDizQualEComoTrocar(CapturedOutput saida) throws IOException {
        try (ServerSocket ocupada = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            naoLiga(saida, "A porta " + ocupada.getLocalPort() + " já está em uso. Feche o programa que a usa ou escolha"
                    + " outra em SERVER_PORT", "--SERVER_PORT=" + ocupada.getLocalPort());
        }
    }

    @Test
    void bancoQueNaoAbreDizQualEOQueConferir(CapturedOutput saida) throws IOException {
        Path texto = Files.writeString(lugar.resolve("texto.db"), "isto não é um banco de dados, só um texto ".repeat(9));

        naoLiga(saida, "Não consegui abrir o banco " + texto + ". Confira", "--SQLITE_ARQUIVO=" + texto);
        naoLiga(saida, "Não consegui abrir o banco " + lugar + ". Confira", "--SQLITE_ARQUIVO=" + lugar);
        assertThat(texto).content().startsWith("isto não é um banco");
    }

    /** O programa espera um segundo antes de desistir de um banco: um início depois do outro, eram dez segundos parados. */
    @Test
    void inicioQueFalhaNaoDeixaTravaNemConexaoAberta() throws Exception {
        String texto = "isto não é um banco de dados, só um texto ".repeat(9);
        List<Path> bancos = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            bancos.add(Files.writeString(lugar.resolve("texto" + i + ".db"), texto));
        }
        Path banco = bancos.getFirst();
        UnixOperatingSystemMXBean sistema = (UnixOperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        assertThatThrownBy(() -> liga("--SQLITE_ARQUIVO=" + banco).close()).isInstanceOf(Exception.class);

        long antes = sistema.getOpenFileDescriptorCount();
        try (ExecutorService inicios = Executors.newFixedThreadPool(5)) {
            List<Future<?>> falhas = new ArrayList<>();
            for (Path ruim : bancos) {
                falhas.add(inicios.submit(() -> naoAbre(ruim)));
            }
            for (Future<?> falha : falhas) {
                falha.get();
            }
        }

        assertThat(sistema.getOpenFileDescriptorCount()).isLessThan(antes + 10);
        for (Path ruim : bancos) {
            ArquivoDoBanco.reserva(ruim).close();
        }
        Files.delete(banco);
        try (ConfigurableApplicationContext depois = liga("--SQLITE_ARQUIVO=" + banco)) {
            assertThat(depois.isRunning()).isTrue();
        }
    }

    private void naoAbre(Path banco) {
        SpringApplication programa = programa();
        // O log é um só para todos, e já está montado: dois inícios ao mesmo tempo o desmontariam um do outro.
        programa.setListeners(programa.getListeners().stream()
                .filter(ouvinte -> !(ouvinte instanceof LoggingApplicationListener)).toList());
        assertThatThrownBy(() -> programa.run("--SQLITE_ARQUIVO=" + banco).close())
                .hasStackTraceContaining("Não consegui abrir o banco " + banco);
    }

    @Test
    void segundaCopiaNaoLigaEAPrimeiraContinua(CapturedOutput saida) throws IOException {
        Path banco = Files.createDirectory(lugar.resolve("dados")).resolve("diario.db");
        Path atalho = Files.createSymbolicLink(lugar.resolve("atalho"), banco.getParent()).resolve("diario.db");

        try (ConfigurableApplicationContext primeira = liga("--SQLITE_ARQUIVO=" + banco)) {
            naoLiga(saida, "Outra cópia do programa já está usando o banco " + atalho, "--SQLITE_ARQUIVO=" + atalho);
            long abertosAntes = ((UnixOperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean())
                    .getOpenFileDescriptorCount();
            for (int i = 0; i < 15; i++) {
                assertThatThrownBy(() -> ArquivoDoBanco.reserva(atalho)).isInstanceOf(FalhaDeInicio.class);
            }
            long abertosDepois = ((UnixOperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean())
                    .getOpenFileDescriptorCount();
            assertThat(abertosDepois).isLessThanOrEqualTo(abertosAntes + 2);
            assertThat(primeira.isRunning()).isTrue();
        }
        try (ConfigurableApplicationContext depois = liga("--SQLITE_ARQUIVO=" + atalho)) {
            assertThat(depois.isRunning()).isTrue();
        }
    }

    @Test
    void erroDesconhecidoDizAClasseEOQueConferirSemAMensagem(CapturedOutput saida) {
        naoLiga(saida, "Confira SERVER_PORT, SQLITE_ARQUIVO e PASTA_ENTRADA.", "--SERVER_SERVLET_SESSION_TIMEOUT=segredo123",
                "--server.servlet.session.timeout=segredo123");
        assertThat(saida).contains("O programa não conseguiu ligar (").doesNotContain("segredo123");
    }

    private void naoLiga(CapturedOutput saida, String frase, String... configuracao) {
        assertThatThrownBy(() -> liga(configuracao).close()).isInstanceOf(Exception.class);
        assertThat(saida.getAll().lines().filter(linha -> linha.contains("ERROR") && linha.contains(frase))).hasSize(1);
        assertThat(saida).doesNotContain("\tat ", "Caused by", "APPLICATION FAILED");
    }

    /** O que vem em configuracao vale mais do que o padrão daqui. */
    private ConfigurableApplicationContext liga(String... configuracao) {
        return programa().run(configuracao);
    }

    private SpringApplication programa() {
        SpringApplication programa = new SpringApplication(AppApplication.class);
        programa.setDefaultProperties(Map.of("PASTA_ENTRADA", lugar.toString(), "SERVER_PORT", "0",
                "SQLITE_ARQUIVO", lugar.resolve("diario.db").toString()));
        return programa;
    }
}
