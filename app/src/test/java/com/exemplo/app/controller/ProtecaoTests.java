package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.Resposta;
import com.exemplo.app.RespostaDoMcp;
import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O que impede um site aberto no navegador, ou outra máquina da rede, de ler o diário. */
class ProtecaoTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final String DETALHES = "/detalhes?dia=2026-12-23&projeto=1&linha=outros";
    private static final List<String> ROTAS = List.of("/", "/?dia=2026-12-23", DETALHES, "/busca?texto=fazer", "/conversa?sessao=s1&mensagem=u", "/nao-existe", "/estilo.css", "/error", "/teste/quebrada", "/mcp");
    private static final String FERRAMENTAS = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";

    @Test
    void enderecoDeOutroSiteSempreRecusado() throws Exception {
        escreve("s1.jsonl", acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1"));
        rodada.executa();

        for (String rota : ROTAS) {
            for (String host : List.of("mau.exemplo", "mau.exemplo:8080", "localhost.mau.exemplo", "127.0.0.1.mau.exemplo",
                    "localhost.", "127.0.0.2", "0.0.0.0", "[::2]:8080", "192.168.0.10:8080", "mau.localhost",
                    "localhost:0", "localhost:65536", "127.0.0.1:99999", "[::1]:99999", "localhost:")) {
                recusa(pede("GET", rota, "Host: " + host), rota + " com Host " + host);
            }
            for (String origem : List.of("http://mau.exemplo", "null", "https://localhost:8080", "http://localhost",
                    "http://localhost:8081", "http://127.0.0.1:8080", "http://localhost:8080/",
                    "http://localhost:8080.mau.exemplo", "")) {
                recusa(pede("GET", rota, "Host: localhost:8080", "Origin: " + origem), rota + " com Origin " + origem);
            }
            recusa(pede("GET", rota, "Host: localhost:8080", "Origin: http://localhost:8080",
                    "Origin: http://mau.exemplo"), rota + " com duas origens");
            Resposta doisHosts = pede("GET", rota, "Host: localhost", "Host: mau.exemplo");
            assertThat(doisHosts.codigo()).as(rota + " com dois hosts").isIn(400, 403);
            assertThat(doisHosts.corpo()).as(rota + " com dois hosts").doesNotContain("loja-api");
            recusa(pede("GET", rota, "Host: mau.exemplo", "X-Forwarded-Host: localhost"),
                    rota + " com Host mau e X-Forwarded-Host localhost");
            recusa(pede("GET", rota), rota + " sem Host");
            // O Tomcat recusa TRACE por conta própria, antes de chamar o programa.
            recusa(pede("TRACE", rota, "Host: mau.exemplo"), "TRACE " + rota + " com Host de outro site");
            recusa(pede("TRACE", rota, DAQUI, "Origin: http://mau.exemplo"), "TRACE " + rota + " com Origin de outro site");
        }
        for (String metodo : List.of("POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD", "TRACE", "CONNECT")) {
            assertThat(pede(metodo, "/", "Host: mau.exemplo").codigo()).as(metodo).isEqualTo(403);
        }
        for (String metodo : List.of("POST", "PUT", "OPTIONS")) {
            recusa(pede(metodo, "/mcp", "Host: mau.exemplo"), metodo + " /mcp com Host de outro site");
        }
        recusa(RespostaDoMcp.crua(porta, FERRAMENTAS, "Host: mau.exemplo"), "ferramentas com Host de outro site");
        recusa(RespostaDoMcp.crua(porta, FERRAMENTAS, DAQUI, "Origin: http://mau.exemplo"), "ferramentas com Origin de outro site");
        recusa(RespostaDoMcp.crua(porta, FERRAMENTAS, DAQUI, "Origin: null"), "ferramentas com Origin null");
        assertThat(pede("OPTIONS", "*", "Host: mau.exemplo").codigo()).isEqualTo(403);
        assertThat(pede("OPTIONS", "*", DAQUI, "Origin: http://mau.exemplo").codigo()).isEqualTo(403);
    }

    private static void recusa(Resposta resposta, String caso) {
        assertThat(resposta.codigo()).as(caso).isEqualTo(403);
        assertThat(resposta.corpo()).as(caso).contains("Pedido recusado").doesNotContain("loja-api");
        assertThat(resposta.cabecalhos().get("Content-Language")).as(caso).containsExactly("pt-BR");
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost", "localhost:8080", "LocalHost:1", "127.0.0.1", "127.0.0.1:65535", "[::1]",
            "[::1]:8080"})
    void enderecoDoProprioComputadorEAtendidoComOuSemOrigem(String host) throws Exception {
        assertThat(pede("GET", "/", "Host: " + host).codigo()).isEqualTo(200);
        assertThat(pede("GET", "/", "Host: " + host, "Origin: http://" + host).codigo()).isEqualTo(200);
        assertThat(RespostaDoMcp.crua(porta, FERRAMENTAS, "Host: " + host, "Origin: http://" + host).corpo())
                .contains("buscar_conversas");
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "HEAD", "PUT", "DELETE", "PATCH", "OPTIONS", "TRACE", "INVENTADO"})
    void mcpSoAceitaPost(String metodo) throws Exception {
        assertThat(pede(metodo, "/mcp", DAQUI).codigo()).isEqualTo(405);
        assertThat(pede(metodo, "/%6dcp;x=1", DAQUI).codigo()).isEqualTo(405);
    }

    /** O contexto dos testes pede para escutar em todos os endereços: nem assim o programa obedece. */
    @Test
    void atendeSoNoProprioComputador() throws Exception {
        assertThat(pede("GET", "/", DAQUI).codigo()).isEqualTo(200);

        List<InetAddress> outros = new ArrayList<>(List.of(InetAddress.getByName("127.0.0.2")));
        NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(endereco -> !"127.0.0.1".equals(endereco.getHostAddress())).forEach(outros::add);
        assertThat(outros).allSatisfy(endereco -> assertThat(atende(endereco)).isFalse());
    }

    private boolean atende(InetAddress endereco) {
        try (Socket conexao = new Socket()) {
            conexao.connect(new InetSocketAddress(endereco, porta), 2000);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Test
    void todaRespostaTemCabecalhosDeProtecao() throws Exception {
        todasAsRespostas().forEach((caso, resposta) -> assertThat(resposta.cabecalhos()).as(caso)
                .containsEntry("Content-Security-Policy", List.of("default-src 'none'; style-src 'self'; img-src 'self'; "
                        + "form-action 'self'; base-uri 'none'; frame-ancestors 'none'"))
                .containsEntry("X-Content-Type-Options", List.of("nosniff"))
                .containsEntry("Referrer-Policy", List.of("no-referrer"))
                .containsEntry("X-Frame-Options", List.of("DENY")));
    }

    @Test
    void nenhumaRespostaLiberaOutroSite() throws Exception {
        todasAsRespostas().forEach((caso, resposta) -> assertThat(resposta.cabecalhos().keySet()).as(caso)
                .noneMatch(nome -> nome.toLowerCase().startsWith("access-control-")));
    }

    private Map<String, Resposta> todasAsRespostas() throws IOException {
        String consulta = "Access-Control-Request-Method: GET";
        Map<String, Resposta> respostas = new LinkedHashMap<>();
        respostas.put("200", pede("GET", "/", DAQUI));
        respostas.put("200 detalhes", pede("GET", DETALHES, DAQUI));
        respostas.put("400 data errada", pede("GET", "/?dia=ontem", DAQUI));
        respostas.put("404 projeto", pede("GET", DETALHES.replace("projeto=1", "projeto=999999"), DAQUI));
        respostas.put("200 HEAD", pede("HEAD", "/", DAQUI));
        respostas.put("200 com X-Forwarded-Host", pede("GET", "/", DAQUI, "X-Forwarded-Host: mau.exemplo"));
        respostas.put("200 com Origin", pede("GET", "/", DAQUI, "Origin: http://localhost"));
        respostas.put("200 estático", pede("GET", "/estilo.css", DAQUI));
        respostas.put("200 OPTIONS", pede("OPTIONS", "/", DAQUI));
        respostas.put("200 OPTIONS de navegador", pede("OPTIONS", "/", DAQUI, "Origin: http://localhost", consulta));
        respostas.put("200 OPTIONS do servidor", pede("OPTIONS", "*", DAQUI));
        respostas.put("400 letra proibida", pede("GET", "/{", DAQUI));
        respostas.put("400 código torto", pede("GET", "/%zz", DAQUI));
        respostas.put("403 Host vazio", Resposta.deHttp11(porta, "GET", "/", "Host:"));
        respostas.put("400 sem Host em HTTP/1.1", Resposta.deHttp11(porta, "GET", "/"));
        respostas.put("403 Host torto", pede("GET", "/", "Host: a b"));
        respostas.put("403 dois Hosts", pede("GET", "/", DAQUI, DAQUI));
        respostas.put("403", pede("GET", "/", "Host: mau.exemplo"));
        respostas.put("403 Origin", pede("GET", "/", DAQUI, "Origin: http://mau.exemplo"));
        respostas.put("403 OPTIONS", pede("OPTIONS", "/", DAQUI, "Origin: http://mau.exemplo", consulta));
        respostas.put("403 OPTIONS do servidor", pede("OPTIONS", "*", "Host: mau.exemplo"));
        respostas.put("403 OPTIONS do servidor com Origin", pede("OPTIONS", "*", DAQUI, "Origin: http://mau.exemplo"));
        respostas.put("404", pede("GET", "/nao-existe", DAQUI));
        respostas.put("405", pede("POST", "/", DAQUI));
        respostas.put("405 estático", pede("POST", "/estilo.css", DAQUI));
        respostas.put("405 TRACE", pede("TRACE", "/", DAQUI));
        respostas.put("403 TRACE", pede("TRACE", "/", "Host: mau.exemplo"));
        respostas.put("403 TRACE com Origin", pede("TRACE", "/", DAQUI, "Origin: http://mau.exemplo"));
        respostas.put("500", pede("GET", "/teste/quebrada", DAQUI));
        respostas.put("200 MCP", RespostaDoMcp.crua(porta, FERRAMENTAS, DAQUI));
        respostas.put("200 MCP com erro", RespostaDoMcp.crua(porta, FERRAMENTAS.replace("tools/list", "nada"), DAQUI));
        respostas.put("202 MCP", RespostaDoMcp.crua(porta, FERRAMENTAS.replace("\"id\":1,", ""), DAQUI));
        respostas.put("400 MCP", RespostaDoMcp.crua(porta, "{", DAQUI));
        respostas.put("403 MCP", RespostaDoMcp.crua(porta, FERRAMENTAS, "Host: mau.exemplo"));
        respostas.put("405 MCP", pede("GET", "/mcp", DAQUI));
        respostas.put("405 MCP OPTIONS de navegador", pede("OPTIONS", "/mcp", DAQUI, "Origin: http://localhost", consulta));
        respostas.forEach((caso, resposta) ->
                assertThat(resposta.codigo()).as(caso).isEqualTo(Integer.parseInt(caso.substring(0, 3))));
        return respostas;
    }
}
