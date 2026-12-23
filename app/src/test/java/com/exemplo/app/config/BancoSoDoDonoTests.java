package com.exemplo.app.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.exemplo.app.AppApplication;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class BancoSoDoDonoTests {

    private static final List<String> ARQUIVOS = List.of("diario.db", "diario.db-wal", "diario.db-shm", "diario.db.trava");

    @TempDir
    Path lugar;

    @Test
    void bancoNasceSoDoDono(CapturedOutput saida) throws Exception {
        Path pasta = lugar.resolve("nova/mais nova");

        try (ConfigurableApplicationContext programa = sobe(pasta)) {
            assertThat(permissao(lugar.resolve("nova"))).isEqualTo("rwx------");
            assertThat(permissao(pasta)).isEqualTo("rwx------");
            confereArquivos(pasta);
        }
        assertThat(saida).doesNotContain("chmod");
    }

    @Test
    void pastaQueJaExistiaFicaComoEstava() throws Exception {
        Path pasta = Files.createDirectory(lugar.resolve("aberta"));
        muda(pasta, "rwxrwxrwx");

        try (ConfigurableApplicationContext programa = sobe(pasta)) {
            assertThat(permissao(pasta)).isEqualTo("rwxrwxrwx");
            confereArquivos(pasta);
        }
    }

    /** Como ficou o banco de quem usou a versão que não cuidava disso e caiu à força, com o -wal e o -shm no lugar. */
    @Test
    void bancoAbertoDeAntesPassaASerSoDoDono() throws Exception {
        Path antes = lugar.resolve("antes");
        Path pasta = Files.createDirectory(lugar.resolve("copia"));
        muda(pasta, "rwxr-xr-x");
        try (ConfigurableApplicationContext programa = sobe(antes)) {
            for (String arquivo : List.of("diario.db", "diario.db-wal", "diario.db-shm")) {
                Files.copy(antes.resolve(arquivo), pasta.resolve(arquivo), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.createFile(pasta.resolve("diario.db.trava"));
        for (String arquivo : ARQUIVOS) {
            muda(pasta.resolve(arquivo), "rw-rw-rw-");
        }

        try (ConfigurableApplicationContext programa = sobe(pasta)) {
            confereArquivos(pasta);
            assertThat(permissao(pasta)).isEqualTo("rwxr-xr-x");
        }
    }

    /** /proc/version é do root e todos leem: nem o root consegue mudar, então o teste nunca estraga a máquina. */
    @Test
    void semConseguirMudarAPermissaoAvisaESegue(CapturedOutput saida) throws Exception {
        Path deOutraPessoa = Path.of("/proc/version");
        assumeTrue(Files.exists(deOutraPessoa));

        ArquivoDoBanco.fechaParaOsOutros(deOutraPessoa);

        assertThat(permissao(deOutraPessoa)).isEqualTo("r--r--r--");
        assertThat(saida).contains("WARN", "podem abrir o arquivo /proc/version", "chmod 600");
    }

    private ConfigurableApplicationContext sobe(Path pasta) {
        return SpringApplication.run(AppApplication.class, "--PASTA_ENTRADA=" + lugar, "--SERVER_PORT=0",
                "--SQLITE_ARQUIVO=" + pasta.resolve("diario.db"));
    }

    private static void confereArquivos(Path pasta) {
        assertThat(ARQUIVOS).allSatisfy(arquivo ->
                assertThat(permissao(pasta.resolve(arquivo))).as(arquivo).isEqualTo("rw-------"));
    }

    private static String permissao(Path caminho) throws IOException {
        return PosixFilePermissions.toString(Files.getPosixFilePermissions(caminho));
    }

    private static void muda(Path caminho, String permissao) throws IOException {
        Files.setPosixFilePermissions(caminho, PosixFilePermissions.fromString(permissao));
    }
}
