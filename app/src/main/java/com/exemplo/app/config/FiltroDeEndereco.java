package com.exemplo.app.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.catalina.AccessLog;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;

/**
 * Um site aberto no navegador não pode ler o diário: só passa pedido feito ao próprio computador, e toda resposta sai
 * protegida. É uma válvula do Tomcat, e não um filtro comum, porque ele responde sozinho a alguns pedidos (TRACE,
 * OPTIONS *, endereço malfeito) antes de qualquer filtro.
 */
class FiltroDeEndereco extends ValveBase implements AccessLog {

    private static final Pattern DAQUI = Pattern.compile("(?:localhost|127\\.0\\.0\\.1|\\[::1])(?::(\\d{1,5}))?",
            Pattern.CASE_INSENSITIVE);
    private static final String MCP = "/mcp";
    private static final int MAIOR_PORTA = 65535;
    private static final Map<String, String> PROTECAO = Map.of(
            "Content-Security-Policy", "default-src 'none'; style-src 'self'; img-src 'self'; form-action 'self'; "
                    + "base-uri 'none'; frame-ancestors 'none'",
            "X-Content-Type-Options", "nosniff",
            "Referrer-Policy", "no-referrer",
            "X-Frame-Options", "DENY");

    FiltroDeEndereco() {
        super(true);
    }

    /** O erro posto aqui vale mais do que o do Tomcat, pula o programa e ainda ganha a página própria. */
    @Override
    public void invoke(Request pedido, Response resposta) throws IOException, ServletException {
        PROTECAO.forEach(resposta::setHeader);
        if (!aceita(pedido)) {
            resposta.sendError(semHostLido(pedido, resposta) ? HttpServletResponse.SC_BAD_REQUEST
                    : HttpServletResponse.SC_FORBIDDEN);
        } else if (MCP.equals(pedido.getDecodedRequestURI()) && !"POST".equals(pedido.getMethod())) {
            resposta.setHeader("Allow", "POST");
            resposta.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
        getNext().invoke(pedido, resposta);
    }

    /**
     * O Tomcat anota aqui todo pedido. O que ele responde sozinho não passa por invoke e ainda não foi enviado: é a única
     * chance de proteger. Nos outros, a resposta já saiu.
     */
    @Override
    public void log(Request pedido, Response resposta, long tempo) {
        if (resposta.isCommitted()) {
            return;
        }
        PROTECAO.forEach(resposta::setHeader);
        if (resposta.getStatus() < HttpServletResponse.SC_BAD_REQUEST && !aceita(pedido)) {
            resposta.setStatus(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    @Override
    public void setRequestAttributesEnabled(boolean ligado) {
        // Só interessa a quem escreve um registro de acessos, e aqui nada é escrito.
    }

    @Override
    public boolean getRequestAttributesEnabled() {
        return false;
    }

    /** O Tomcat já ia responder 400 e o Host não veio, ou não deu para ler: 400 diz melhor o que houve. */
    private static boolean semHostLido(Request pedido, Response resposta) {
        return resposta.getStatus() == HttpServletResponse.SC_BAD_REQUEST && pedido.getHeader("Host") == null;
    }

    /** Usa os cabeçalhos crus: o nome que o Tomcat calcula pode vir de outro lugar do pedido. */
    private static boolean aceita(HttpServletRequest pedido) {
        List<String> hosts = Collections.list(pedido.getHeaders("Host"));
        if (hosts.size() != 1 || !eDaqui(hosts.getFirst())) {
            return false;
        }
        String endereco = "http://" + hosts.getFirst();
        return Collections.list(pedido.getHeaders("Origin")).stream().allMatch(endereco::equalsIgnoreCase);
    }

    private static boolean eDaqui(String host) {
        Matcher partes = DAQUI.matcher(host);
        if (!partes.matches()) {
            return false;
        }
        String porta = partes.group(1);
        return porta == null || Integer.parseInt(porta) >= 1 && Integer.parseInt(porta) <= MAIOR_PORTA;
    }
}
