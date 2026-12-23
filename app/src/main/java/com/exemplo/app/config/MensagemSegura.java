package com.exemplo.app.config;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/** No log, só o nosso código fala: a mensagem de uma biblioteca pode trazer conteúdo de registro ou de pedido. */
public class MensagemSegura extends ClassicConverter {

    private static final String NOSSO = "com.exemplo.app.";

    @Override
    public String convert(ILoggingEvent evento) {
        if (evento.getLoggerName().startsWith(NOSSO)) {
            return evento.getFormattedMessage();
        }
        String erro = evento.getThrowableProxy() == null ? "" : " " + evento.getThrowableProxy().getClassName();
        return "[mensagem de biblioteca omitida]" + erro;
    }
}
