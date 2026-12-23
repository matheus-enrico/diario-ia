package com.exemplo.app.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalysisReporter;

/** Escreve só a frase. O aviso do próprio Spring Boot fica desligado no logback-spring.xml. */
class AvisoDeInicio implements FailureAnalysisReporter {

    private static final Logger LOG = LoggerFactory.getLogger(AvisoDeInicio.class);

    @Override
    public void report(FailureAnalysis analise) {
        LOG.error("{}", analise.getDescription());
    }
}
