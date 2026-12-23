package com.exemplo.app.config;

import com.exemplo.app.model.Erro;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.web.server.PortInUseException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/** Transforma em uma frase nossa qualquer erro que impeça o programa de ligar. É a primeira da fila do Spring Boot. */
@Order(Ordered.HIGHEST_PRECEDENCE)
class AnaliseDeInicio implements FailureAnalyzer {

    @Override
    public FailureAnalysis analyze(Throwable falha) {
        Throwable causa = falha;
        while (causa.getCause() != null && !conhecida(causa)) {
            causa = causa.getCause();
        }
        return new FailureAnalysis(frase(causa), null, falha);
    }

    private static boolean conhecida(Throwable erro) {
        return erro instanceof FalhaDeInicio || erro instanceof PortInUseException;
    }

    private static String frase(Throwable causa) {
        return switch (causa) {
            case FalhaDeInicio falha -> falha.frase();
            case PortInUseException porta -> "A porta " + porta.getPort() + " já está em uso. Feche o programa que a usa ou"
                    + " escolha outra em SERVER_PORT, como SERVER_PORT=8081.";
            default -> "O programa não conseguiu ligar (" + Erro.resumo(causa)
                    + "). Confira SERVER_PORT, SQLITE_ARQUIVO e PASTA_ENTRADA.";
        };
    }
}
