package com.exemplo.app.config;

import com.exemplo.app.model.Erro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

/** Sem isto, a thread que morre escreve a pilha e a mensagem do erro direto na saída, por fora do log. */
@Configuration
class LogConfig {

    private static final Logger LOG = LoggerFactory.getLogger(LogConfig.class);

    LogConfig() {
        Thread.setDefaultUncaughtExceptionHandler((thread, erro) ->
                LOG.error("Uma thread parou por um erro inesperado. {}", Erro.resumo(erro)));
    }
}
