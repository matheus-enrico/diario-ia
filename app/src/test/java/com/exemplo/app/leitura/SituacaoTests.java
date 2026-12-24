package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.exemplo.app.AppApplication;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import com.exemplo.app.service.leitura.Rodada;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.util.FileSystemUtils;
import org.sqlite.Function;
import org.sqlite.SQLiteConnection;

/** O que a página diz sobre a leitura. */
class SituacaoTests extends TesteDoDiario {

    private static final String NAO_EXISTE = "A pasta de registros não existe";
    private static final String VAZIA = "A pasta de registros está vazia";
    private static final String SEM_PERMISSAO = "O programa não tem permissão para ler a pasta de registros";

    @TempDir
    Path lugar;

    @Test
    void pastaQueNaoExisteEDitaNaPaginaELidaQuandoAparece() throws Exception {
        FileSystemUtils.deleteRecursively(ENTRADA);
        rodada.executa();
        assertThat(pagina()).contains(NAO_EXISTE, ENTRADA.toString())
                .doesNotContain(VAZIA, SEM_PERMISSAO, "Nenhuma ação");

        apareceELe();
    }

    @Test
    void pastaVaziaEDitaNaPaginaELidaQuandoChegaRegistro() throws Exception {
        rodada.executa();
        assertThat(pagina()).contains(VAZIA, ENTRADA.toString())
                .doesNotContain(NAO_EXISTE, SEM_PERMISSAO, "Nenhuma ação");

        apareceELe();
    }

    @Test
    void pastaSemPermissaoEDitaNaPaginaELidaQuandoAbre() throws Exception {
        escreve("s1.jsonl", acao("s1"));
        for (String fechada : new String[] {"---------", "r--------", "--x------"}) {
            Files.setPosixFilePermissions(ENTRADA, PosixFilePermissions.fromString(fechada));
            try {
                assumeFalse(Files.isReadable(ENTRADA) && Files.isExecutable(ENTRADA), "o root abre tudo");
                rodada.executa();
                assertThat(pagina()).as(fechada).contains(SEM_PERMISSAO, ENTRADA.toString())
                        .doesNotContain(NAO_EXISTE, VAZIA, "Nenhuma ação");
            } finally {
                Files.setPosixFilePermissions(ENTRADA, PosixFilePermissions.fromString("rwx------"));
            }
        }

        apareceELe();
    }

    @Test
    void pastaQueSomeDepoisDeLidaNaoEscondeOQueJaFoiGuardado() throws Exception {
        apareceELe();
        FileSystemUtils.deleteRecursively(ENTRADA);

        rodada.executa();

        assertThat(pagina()).contains(NAO_EXISTE);
        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void registrosSemAcaoNaoSaoPastaVazia() throws Exception {
        escreve("s1.jsonl", "{\"type\":\"summary\"}");

        rodada.executa();

        assertThat(pagina()).contains("Nenhuma ação encontrada nos registros.").doesNotContain("A pasta de registros");
    }

    @Test
    void pastaQueEArquivoComumDizQueNaoExiste() throws Exception {
        Path arquivo = Files.writeString(lugar.resolve("nao-e-pasta.txt"), "conteudo");
        try (ConfigurableApplicationContext programa = SpringApplication.run(AppApplication.class,
                "--PASTA_ENTRADA=" + arquivo, "--SQLITE_ARQUIVO=" + lugar.resolve("diario-arquivo.db"),
                "--SERVER_PORT=0", "--diario.rodada-automatica=false")) {
            programa.getBean(Rodada.class).executa();
            assertThat(paginaDe(programa)).contains(NAO_EXISTE, arquivo.toString()).doesNotContain(VAZIA, SEM_PERMISSAO, "Nenhuma ação");
        }
    }

    @Test
    void pastaQueEAtalhoParaPastaDeVerdadeELida() throws Exception {
        Path real = Files.createDirectory(lugar.resolve("real"));
        Files.writeString(real.resolve("s1.jsonl"), acao("s1") + "\n");
        Path atalho = Files.createSymbolicLink(lugar.resolve("atalho"), real);
        try (ConfigurableApplicationContext programa = SpringApplication.run(AppApplication.class,
                "--PASTA_ENTRADA=" + atalho, "--SQLITE_ARQUIVO=" + lugar.resolve("diario-atalho.db"),
                "--SERVER_PORT=0", "--diario.rodada-automatica=false")) {
            programa.getBean(Rodada.class).executa();
            assertThat(paginaDe(programa)).contains("loja-api", "Rodou 1 outro comando").doesNotContain("A pasta de registros");
        }
    }

    @Test
    void subpastaSemPermissaoSemOutrosRegistrosDizSemPermissao() throws Exception {
        Path sub = Files.createDirectory(ENTRADA.resolve("fechada"));
        Files.writeString(sub.resolve("s1.jsonl"), acao("s1") + "\n");
        Files.setPosixFilePermissions(sub, PosixFilePermissions.fromString("---------"));
        try {
            assumeFalse(Files.isReadable(sub), "o root abre tudo");
            rodada.executa();
            assertThat(pagina()).contains(SEM_PERMISSAO, ENTRADA.toString()).doesNotContain(NAO_EXISTE, VAZIA, "Nenhuma ação");
        } finally {
            Files.setPosixFilePermissions(sub, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private void apareceELe() throws Exception {
        escreve("s1.jsonl", acao("s1"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
        assertThat(pagina()).doesNotContain("A pasta de registros", "permissão", "Lendo registros");
    }

    /** Uma função do banco segura a gravação do 13º arquivo, como faria um disco lento, até o teste soltar. */
    @Test
    void duranteAPrimeiraLeituraAPaginaRespondeEMostraOAndamento() throws Exception {
        Path entrada = Files.createDirectory(lugar.resolve("projects"));
        for (int i = 1; i <= 77; i++) {
            Path registro = Files.writeString(entrada.resolve("s" + i + ".jsonl"), acao("s" + i) + "\n");
            Files.setLastModifiedTime(registro, FileTime.from(Instant.parse("2026-12-01T00:00:00Z").plusSeconds(i)));
        }
        CountDownLatch chegou = new CountDownLatch(1);
        CountDownLatch solta = new CountDownLatch(1);
        try (ConfigurableApplicationContext programa = SpringApplication.run(AppApplication.class,
                "--PASTA_ENTRADA=" + entrada, "--SQLITE_ARQUIVO=" + lugar.resolve("diario.db"), "--SERVER_PORT=0",
                "--diario.rodada-automatica=false")) {
            seguraNo("toolu_s13", programa.getBean("bancoDeGravacao", HikariDataSource.class), chegou, solta);
            assertThat(paginaDe(programa)).contains("Procurando registros").doesNotContain("Nenhuma ação");

            Thread leitura = Thread.ofPlatform().start(programa.getBean(Rodada.class)::executa);
            try {
                assertThat(chegou.await(20, TimeUnit.SECONDS)).isTrue();
                assertThat(paginaDe(programa)).contains("Lendo registros: 12 de 77 arquivos", "Rodou 12 outros comandos");
            } finally {
                solta.countDown();
                leitura.join(20_000);
            }
            assertThat(paginaDe(programa)).contains("Rodou 77 outros comandos").doesNotContain("Lendo registros");

            // Depois da primeira leitura, novos arquivos não voltam a mostrar o andamento.
            for (int i = 78; i <= 79; i++) {
                Path registro = Files.writeString(entrada.resolve("s" + i + ".jsonl"), acao("s" + i) + "\n");
                Files.setLastModifiedTime(registro,
                        FileTime.from(Instant.parse("2026-12-01T00:00:00Z").plusSeconds(i)));
            }
            CountDownLatch chegouSegunda = new CountDownLatch(1);
            CountDownLatch soltaSegunda = new CountDownLatch(1);
            seguraNo("toolu_s79", programa.getBean("bancoDeGravacao", HikariDataSource.class), chegouSegunda,
                    soltaSegunda);
            Thread segunda = Thread.ofPlatform().start(programa.getBean(Rodada.class)::executa);
            try {
                assertThat(chegouSegunda.await(20, TimeUnit.SECONDS)).isTrue();
                assertThat(paginaDe(programa)).doesNotContain("Lendo registros");
            } finally {
                soltaSegunda.countDown();
                removeGatilho(programa.getBean("bancoDeGravacao", HikariDataSource.class));
                segunda.join(20_000);
            }
            assertThat(paginaDe(programa)).contains("Rodou 79 outros comandos").doesNotContain("Lendo registros");
        }
    }

    @Test
    void umArquivoSoFicaNoSingular() throws Exception {
        Path entrada = Files.createDirectory(lugar.resolve("projects"));
        Files.writeString(entrada.resolve("s1.jsonl"), acao("s1") + "\n");
        CountDownLatch chegou = new CountDownLatch(1);
        CountDownLatch solta = new CountDownLatch(1);
        try (ConfigurableApplicationContext programa = SpringApplication.run(AppApplication.class,
                "--PASTA_ENTRADA=" + entrada, "--SQLITE_ARQUIVO=" + lugar.resolve("diario.db"), "--SERVER_PORT=0",
                "--diario.rodada-automatica=false")) {
            seguraNo("toolu_s1", programa.getBean("bancoDeGravacao", HikariDataSource.class), chegou, solta);
            Thread leitura = Thread.ofPlatform().start(programa.getBean(Rodada.class)::executa);
            try {
                assertThat(chegou.await(20, TimeUnit.SECONDS)).isTrue();
                assertThat(paginaDe(programa)).contains("Lendo registros: 0 de 1 arquivo<")
                        .doesNotContain("Nenhuma ação");
            } finally {
                solta.countDown();
                leitura.join(20_000);
            }
        }
    }

    private static void removeGatilho(HikariDataSource banco) throws SQLException {
        try (Connection conexao = banco.getConnection()) {
            conexao.createStatement().execute("DROP TRIGGER IF EXISTS espera");
        }
    }

    private static void seguraNo(String codigo, HikariDataSource banco, CountDownLatch chegou, CountDownLatch solta)
            throws SQLException {
        removeGatilho(banco);
        try (Connection conexao = banco.getConnection()) {
            Function.create(conexao.unwrap(SQLiteConnection.class), "segura", new Function() {
                @Override
                protected void xFunc() throws SQLException {
                    chegou.countDown();
                    try {
                        solta.await(20, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        throw new SQLException(e);
                    }
                    result(1);
                }
            });
            conexao.createStatement().execute("CREATE TRIGGER espera BEFORE INSERT ON acao WHEN NEW.codigo = '" + codigo
                    + "' BEGIN SELECT segura(); END");
        }
    }

    private static String paginaDe(ConfigurableApplicationContext programa) throws IOException {
        int porta = ((WebServerApplicationContext) programa).getWebServer().getPort();
        return Resposta.de(porta, "GET", "/?dia=2026-12-23", "Host: localhost").corpo();
    }

    private static String acao(String sessao) {
        return acoes(sessao, "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_" + sessao);
    }
}
