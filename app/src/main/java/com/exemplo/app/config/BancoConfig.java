package com.exemplo.app.config;

import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** Duas portas para o mesmo banco: uma conexão só para gravar, da rodada, e um grupo que só consegue ler, das páginas. */
@Configuration
class BancoConfig {

    private static final int CONEXOES_DE_LEITURA = 5;
    private static final int ESPERA_MS = 5000;

    private final Path arquivo;

    BancoConfig(@Value("${diario.banco}") Path arquivo) {
        this.arquivo = arquivo.toAbsolutePath();
    }

    @Bean
    HikariDataSource bancoDeGravacao() throws IOException {
        Files.createDirectories(arquivo.getParent());
        HikariDataSource conexoes = conexoes("gravacao", 1);
        atualizaEsquema(conexoes);
        return conexoes;
    }

    @Bean
    @DependsOn("bancoDeGravacao")
    HikariDataSource bancoDeLeitura() {
        HikariDataSource conexoes = conexoes("leitura", CONEXOES_DE_LEITURA);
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

    @Bean
    PlatformTransactionManager transacaoDeGravacao(@Qualifier("bancoDeGravacao") DataSource banco) {
        return new DataSourceTransactionManager(banco);
    }

    private HikariDataSource conexoes(String nome, int quantas) {
        SQLiteConfig opcoes = new SQLiteConfig();
        opcoes.setJournalMode(SQLiteConfig.JournalMode.WAL);
        opcoes.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        opcoes.setBusyTimeout(ESPERA_MS);
        opcoes.enforceForeignKeys(true);
        SQLiteDataSource sqlite = new SQLiteDataSource(opcoes);
        sqlite.setUrl("jdbc:sqlite:" + arquivo);
        HikariDataSource conexoes = new HikariDataSource();
        conexoes.setDataSource(sqlite);
        conexoes.setPoolName(nome);
        conexoes.setMaximumPoolSize(quantas);
        return conexoes;
    }

    /** Aplica os scripts que faltam, em ordem. Cada um termina dizendo o número do esquema que deixou. */
    private static void atualizaEsquema(DataSource banco) {
        JdbcClient cliente = JdbcClient.create(banco);
        int versao = cliente.sql("PRAGMA user_version").query(Integer.class).single();
        TransactionTemplate transacao = new TransactionTemplate(new DataSourceTransactionManager(banco));
        for (Resource script = script(versao + 1); script.exists(); script = script(++versao + 1)) {
            ResourceDatabasePopulator esquema = new ResourceDatabasePopulator(script);
            transacao.executeWithoutResult(situacao -> esquema.execute(banco));
        }
    }

    private static Resource script(int numero) {
        return new ClassPathResource("esquema/%03d.sql".formatted(numero));
    }
}
