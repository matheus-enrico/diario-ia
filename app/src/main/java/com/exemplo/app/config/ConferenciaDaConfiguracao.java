package com.exemplo.app.config;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.logging.LoggingApplicationListener;
import org.springframework.context.ApplicationListener;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;

/** Confere o que a pessoa configurou antes de abrir banco ou porta. Vem logo depois do log, que diz a frase. */
class ConferenciaDaConfiguracao implements ApplicationListener<ApplicationEnvironmentPreparedEvent>, Ordered {

    private static final int MAIOR_PORTA = 65535;

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent evento) {
        Environment configuracao = evento.getEnvironment();
        conferePorta(configuracao.getProperty("server.port", ""));
        confereCaminho("PASTA_ENTRADA", configuracao.getProperty("diario.entrada", ""));
        confereCaminho("SQLITE_ARQUIVO", configuracao.getProperty("diario.banco", ""));
    }

    private static void conferePorta(String porta) {
        if (!porta.strip().matches("\\d{1,5}") || Integer.parseInt(porta.strip()) > MAIOR_PORTA) {
            throw new FalhaDeInicio("SERVER_PORT não é uma porta. Use um número de 0 a 65535, como 8080.");
        }
    }

    private static void confereCaminho(String variavel, String caminho) {
        if (caminho.isBlank()) {
            throw new FalhaDeInicio(variavel + " está vazio. Escreva um caminho ou tire essa configuração, para usar o"
                    + " padrão.");
        }
        try {
            Path.of(caminho);
        } catch (InvalidPathException e) {
            throw new FalhaDeInicio(variavel + " não é um caminho que este computador aceite. Escreva outro.", e);
        }
    }

    @Override
    public int getOrder() {
        return LoggingApplicationListener.DEFAULT_ORDER + 1;
    }
}
