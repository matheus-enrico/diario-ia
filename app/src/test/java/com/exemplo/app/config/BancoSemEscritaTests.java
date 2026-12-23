package com.exemplo.app.config;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.exemplo.app.AppApplication;
import com.sun.management.UnixOperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class BancoSemEscritaTests {

    @TempDir
    Path lugar;

    @Test
    void bancoExistenteSemPermissaoDeEscritaNaoLigaEDizOQueConferir(CapturedOutput saida) throws IOException {
        Path pasta = Files.createDirectory(lugar.resolve("dados"));
        Path entrada = Files.createDirectory(lugar.resolve("registros"));
        Path banco = pasta.resolve("diario.db");
        Files.writeString(entrada.resolve("s1.jsonl"),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1") + "\n");

        try (ConfigurableApplicationContext primeira = liga(entrada, banco)) {
            assertThat(primeira.isRunning()).isTrue();
        }
        Files.setPosixFilePermissions(banco, PosixFilePermissions.fromString("r--------"));
        try {
            assumeFalse(Files.isWritable(banco), "o root escreve em tudo");

            assertThatThrownBy(() -> liga(entrada, banco).close()).isInstanceOf(Exception.class);
            assertThat(saida).contains("Não consegui abrir o banco " + banco);
        } finally {
            Files.setPosixFilePermissions(banco, PosixFilePermissions.fromString("rw-------"));
        }
    }

    /** O arquivo do banco aceita escrita, mas o -wal, por onde toda gravação passa, não. */
    @Test
    void bancoComOWalFechadoNaoLigaEDizOQueConferir(CapturedOutput saida) throws IOException {
        Path entrada = Files.createDirectory(lugar.resolve("registros"));
        Path banco = Files.createDirectory(lugar.resolve("dados")).resolve("diario.db");
        liga(entrada, banco).close();
        Path wal = Files.createFile(banco.resolveSibling("diario.db-wal"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("r--------")));
        assumeFalse(Files.isWritable(wal), "o root escreve em tudo");

        assertThatThrownBy(() -> liga(entrada, banco).close()).isInstanceOf(Exception.class);
        assertThat(saida).contains("Não consegui abrir o banco " + banco);
    }

    /** Num banco válido mas só de leitura, o pool abre a conexão antes de a escrita falhar: precisa fechar tudo. */
    @Test
    void inicioQueFalhaEmBancoSemEscritaFechaOPoolDeConexoes() throws IOException {
        Path entrada = Files.createDirectory(lugar.resolve("registros"));
        Path banco = Files.createDirectory(lugar.resolve("dados")).resolve("diario.db");
        liga(entrada, banco).close();
        Files.setPosixFilePermissions(banco, PosixFilePermissions.fromString("r--------"));
        try {
            assumeFalse(Files.isWritable(banco), "o root escreve em tudo");
            UnixOperatingSystemMXBean sistema = (UnixOperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            assertThatThrownBy(() -> liga(entrada, banco).close()).isInstanceOf(Exception.class);

            long descritoresAntes = sistema.getOpenFileDescriptorCount();
            long threadsAntes = threadsDeGravacao();
            for (int i = 0; i < 10; i++) {
                assertThatThrownBy(() -> liga(entrada, banco).close()).isInstanceOf(Exception.class);
            }

            assertThat(sistema.getOpenFileDescriptorCount()).isLessThan(descritoresAntes + 10);
            assertThat(threadsDeGravacao()).isLessThan(threadsAntes + 10);
        } finally {
            Files.setPosixFilePermissions(banco, PosixFilePermissions.fromString("rw-------"));
        }
    }

    private static long threadsDeGravacao() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().startsWith("gravacao"))
                .count();
    }

    private static ConfigurableApplicationContext liga(Path entrada, Path banco) {
        return SpringApplication.run(AppApplication.class, "--PASTA_ENTRADA=" + entrada, "--SERVER_PORT=0",
                "--SQLITE_ARQUIVO=" + banco, "--diario.rodada-automatica=false");
    }
}
