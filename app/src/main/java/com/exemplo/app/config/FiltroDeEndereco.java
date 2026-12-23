package com.exemplo.app.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Um site aberto no navegador não pode ler o diário: só passa pedido feito ao próprio computador. */
class FiltroDeEndereco implements Filter {

    private static final Pattern DAQUI = Pattern.compile("(?:localhost|127\\.0\\.0\\.1|\\[::1])(?::\\d{1,5})?",
            Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> PROTECAO = Map.of(
            "Content-Security-Policy", "default-src 'none'; style-src 'self'; img-src 'self'; form-action 'self'; "
                    + "base-uri 'none'; frame-ancestors 'none'",
            "X-Content-Type-Options", "nosniff",
            "Referrer-Policy", "no-referrer",
            "X-Frame-Options", "DENY");

    @Override
    public void doFilter(ServletRequest pedido, ServletResponse resposta, FilterChain resto)
            throws IOException, ServletException {
        HttpServletResponse http = (HttpServletResponse) resposta;
        PROTECAO.forEach(http::setHeader);
        // A página de erro do próprio 403 passa por aqui de novo, com o mesmo endereço recusado.
        if (pedido.getDispatcherType() == DispatcherType.ERROR || aceita((HttpServletRequest) pedido)) {
            resto.doFilter(pedido, resposta);
        } else {
            http.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    /** Usa os cabeçalhos crus: o nome que o Tomcat calcula pode vir de outro lugar do pedido. */
    private static boolean aceita(HttpServletRequest pedido) {
        List<String> hosts = Collections.list(pedido.getHeaders("Host"));
        if (hosts.size() != 1 || !DAQUI.matcher(hosts.getFirst()).matches()) {
            return false;
        }
        String endereco = "http://" + hosts.getFirst();
        return Collections.list(pedido.getHeaders("Origin")).stream().allMatch(endereco::equalsIgnoreCase);
    }
}
