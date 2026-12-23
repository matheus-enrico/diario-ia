package com.exemplo.app.config;

import jakarta.servlet.DispatcherType;
import java.net.InetAddress;
import java.net.UnknownHostException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/** Quem consegue falar com o programa. */
@Configuration
class ServidorConfig {

    private static final Logger LOG = LoggerFactory.getLogger(ServidorConfig.class);

    @Bean
    FilterRegistrationBean<FiltroDeEndereco> filtroDeEndereco() {
        FilterRegistrationBean<FiltroDeEndereco> registro = new FilterRegistrationBean<>(new FiltroDeEndereco());
        registro.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }

    /** Vem por último e no código, para que nem SERVER_ADDRESS abra o diário para a rede. */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> soNoProprioComputador() throws UnknownHostException {
        InetAddress daqui = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});
        return servidor -> servidor.setAddress(daqui);
    }

    @EventListener
    void dizOEndereco(WebServerInitializedEvent evento) {
        LOG.info("Diário de IA no ar em http://localhost:{}", evento.getWebServer().getPort());
    }
}
