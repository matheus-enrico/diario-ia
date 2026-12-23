package com.exemplo.app.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArquivoDoBancoTests {

    @TempDir
    Path lugar;

    @Test
    void travaEFechadaQuandoCriacaoDoBancoFalhaDepoisDeTravar() throws Exception {
        Path pasta = Files.createDirectory(lugar.resolve("dados"));
        Path banco = pasta.resolve("diario.db");
        Path trava = pasta.resolve("diario.db.trava");
        Files.createFile(trava, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        Files.setPosixFilePermissions(pasta, PosixFilePermissions.fromString("r-x------"));
        try {
            assumeFalse(Files.isWritable(pasta), "o root escreve em tudo");
            assertThatThrownBy(() -> ArquivoDoBanco.reserva(banco))
                    .isInstanceOf(FalhaDeInicio.class)
                    .hasMessageContaining("Não consegui abrir o banco");
        } finally {
            Files.setPosixFilePermissions(pasta, PosixFilePermissions.fromString("rwx------"));
        }

        try (ArquivoDoBanco reservado = ArquivoDoBanco.reserva(banco)) {
            assertThat(reservado.caminho()).isEqualTo(banco.toRealPath());
        }
    }

    /** Abrir uma fila espera para sempre alguém do outro lado. */
    @Test
    void filaNoLugarDaTravaOuDoBancoERecusadaSemTravar() throws Exception {
        Path comTrava = Files.createDirectory(lugar.resolve("com-trava")).resolve("diario.db");
        fila(comTrava.resolveSibling("diario.db.trava"));
        recusa(comTrava, "diario.db.trava não é um arquivo comum");

        Path banco = Files.createDirectory(lugar.resolve("com-banco")).resolve("diario.db");
        fila(banco);
        recusa(banco, "diario.db não é um arquivo comum");

        Path atalho = Files.createSymbolicLink(lugar.resolve("atalho.db"), banco);
        recusa(atalho, "diario.db não é um arquivo comum");
        assertThat(banco.resolveSibling("diario.db.trava")).doesNotExist();
    }

    @Test
    void bancoApontadoPorAtalhoValePeloCaminhoReal() throws Exception {
        Path banco = Files.createFile(lugar.resolve("diario.db"));
        Path atalho = Files.createSymbolicLink(lugar.resolve("atalho.db"), banco);

        try (ArquivoDoBanco reservado = ArquivoDoBanco.reserva(atalho)) {
            assertThat(reservado.caminho()).isEqualTo(banco.toRealPath());
        }
    }

    /** /proc/version é do root e todos leem: serve de banco de outra pessoa sem precisar ser root para criar um. */
    @Test
    void bancoAbertoDeOutraPessoaERecusado() throws Exception {
        Path deOutraPessoa = Path.of("/proc/version");
        assumeTrue(Files.exists(deOutraPessoa));
        assumeFalse("root".equals(System.getProperty("user.name")), "aqui o arquivo não é de outra pessoa");
        Path atalho = Files.createSymbolicLink(lugar.resolve("atalho.db"), deOutraPessoa);

        recusa(atalho, "é de outra pessoa");
        recusa(atalho, "escolha outro arquivo em SQLITE_ARQUIVO");
    }

    private static void recusa(Path banco, String frase) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThatThrownBy(() -> ArquivoDoBanco.reserva(banco))
                .isInstanceOf(FalhaDeInicio.class).hasMessageContaining(frase)
                .hasMessageContaining("SQLITE_ARQUIVO"));
    }

    private static void fila(Path caminho) throws Exception {
        assertThat(new ProcessBuilder("mkfifo", caminho.toString()).start().waitFor()).isZero();
    }
}
