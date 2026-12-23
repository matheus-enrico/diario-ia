package com.exemplo.app.config;

import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** Duas portas para o mesmo banco: uma conexão só para gravar, da rodada, e um grupo que só consegue ler, das páginas. */
@Configuration
class BancoConfig {

    private static final int CONEXOES_DE_LEITURA = 5;
    private static final int ESPERA_MS = 5000;

    private final Path pedido;

    BancoConfig(@Value("${diario.banco}") String pedido) {
        this.pedido = Path.of(pedido);
    }

    @Bean
    ArquivoDoBanco arquivoDoBanco() {
        return ArquivoDoBanco.reserva(pedido);
    }

    @Bean
    HikariDataSource bancoDeGravacao(ArquivoDoBanco arquivo) {
        HikariDataSource conexoes = conexoes(arquivo, "gravacao", 1);
        boolean pronto = false;
        try {
            confereEscrita(conexoes);
            atualizaEsquema(conexoes);
            pronto = true;
            return conexoes;
        } catch (SQLException | RuntimeException e) {
            throw ArquivoDoBanco.naoAbre(pedido, e);
        } finally {
            if (!pronto) {
                conexoes.close();
            }
        }
    }

    @Bean
    @DependsOn("bancoDeGravacao")
    HikariDataSource bancoDeLeitura(ArquivoDoBanco arquivo) {
        HikariDataSource conexoes = conexoes(arquivo, "leitura", CONEXOES_DE_LEITURA);
        conexoes.setConnectionInitSql("PRAGMA query_only = ON");
        return conexoes;
    }

    @Bean
    JdbcClient gravacao(@Qualifier("bancoDeGravacao") DataSource banco) {
        return JdbcClient.create(banco);
    }

    @Bean
    JdbcClient leitura(@Qualifier("bancoDeLeitura") DataSource banco) {
        return JdbcClient.create(banco);
    }

    /** É a transação de quem não disser qual quer. */
    @Bean
    @Primary
    PlatformTransactionManager transacaoDeGravacao(@Qualifier("bancoDeGravacao") DataSource banco) {
        return new DataSourceTransactionManager(banco);
    }

    /** Para uma página fazer todas as consultas sobre o mesmo retrato do banco. */
    @Bean
    PlatformTransactionManager transacaoDeLeitura(@Qualifier("bancoDeLeitura") DataSource banco) {
        return new DataSourceTransactionManager(banco);
    }

    private static HikariDataSource conexoes(ArquivoDoBanco arquivo, String nome, int quantas) {
        SQLiteConfig opcoes = new SQLiteConfig();
        opcoes.setJournalMode(SQLiteConfig.JournalMode.WAL);
        opcoes.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        opcoes.setBusyTimeout(ESPERA_MS);
        opcoes.enforceForeignKeys(true);
        SQLiteDataSource sqlite = new SQLiteDataSource(opcoes);
        sqlite.setUrl("jdbc:sqlite:" + arquivo.caminho());
        HikariDataSource conexoes = new HikariDataSource();
        conexoes.setDataSource(sqlite);
        conexoes.setPoolName(nome);
        conexoes.setMaximumPoolSize(quantas);
        return conexoes;
    }

    /** Sem isto, um banco em dia que só dá para ler abriria sem erro, e nenhuma rodada conseguiria gravar. */
    private static void confereEscrita(DataSource banco) throws SQLException {
        try (Connection conexao = banco.getConnection(); Statement comando = conexao.createStatement()) {
            comando.execute("BEGIN IMMEDIATE");
            // Num banco só de leitura, o BEGIN IMMEDIATE sozinho passa: é a escrita que falha.
            comando.execute("CREATE TABLE confere_escrita (x)");
            comando.execute("ROLLBACK");
        }
    }

    /** Aplica os scripts que faltam, em ordem. Cada um termina dizendo o número do esquema que deixou. */
    private static void atualizaEsquema(DataSource banco) {
        JdbcClient cliente = JdbcClient.create(banco);
        int versao = cliente.sql("PRAGMA user_version").query(Integer.class).single();
        TransactionTemplate transacao = new TransactionTemplate(new DataSourceTransactionManager(banco));
        for (Resource script = script(versao + 1); script.exists(); script = script(++versao + 1)) {
            String comandos = texto(script);
            // O SQLite separa os comandos sozinho. O separador do Spring cortaria um gatilho no primeiro ponto e vírgula.
            transacao.executeWithoutResult(situacao -> new JdbcTemplate(banco).update(comandos));
        }
    }

    private static String texto(Resource script) {
        try {
            return script.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Resource script(int numero) {
        return new ClassPathResource("esquema/%03d.sql".formatted(numero));
    }
}
