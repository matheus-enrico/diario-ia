package com.exemplo.app.controller.mcp;

import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.ProgramaAvulso;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** O cliente oficial de Java, ligado ao programa em outro processo. */
class ClienteMcpTests {

    @TempDir
    Path lugar;

    @Test
    void clienteComumListaEChamaAsFerramentasEContinuaDepoisDeOProgramaReiniciar() throws Exception {
        Files.writeString(Files.createDirectories(lugar.resolve("projects")).resolve("s1.jsonl"),
                mensagem("user", "s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "u1", "o login falha") + "\n");

        try (ProgramaAvulso programa = ProgramaAvulso.em(lugar);
                McpSyncClient cliente = McpClient.sync(HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + programa.porta())
                        .build()).requestTimeout(Duration.ofSeconds(10)).build()) {
            cliente.initialize();

            List<Tool> ferramentas = cliente.listTools().tools();
            assertThat(ferramentas).extracting(Tool::name).containsExactly("buscar_conversas", "abrir_conversa", "resumo_do_dia");
            assertThat(ferramentas).allSatisfy(ferramenta -> assertThat(ferramenta.annotations().readOnlyHint()).isTrue());
            chamaCadaUma(cliente);

            programa.reinicia();

            chamaCadaUma(cliente);
        }
    }

    private static void chamaCadaUma(McpSyncClient cliente) throws InterruptedException {
        // A primeira leitura dos registros começa quando o programa já atende.
        for (int i = 0; i < 100 && !chama(cliente, "buscar_conversas", Map.of("palavras", "login")).contains("u1"); i++) {
            Thread.sleep(50);
        }
        assertThat(chama(cliente, "buscar_conversas", Map.of("palavras", "login"))).contains("Sessão: s1", "o login falha");
        assertThat(chama(cliente, "abrir_conversa", Map.of("sessao", "s1", "mensagem", "u1"))).contains("o login falha");
        assertThat(chama(cliente, "resumo_do_dia", Map.of("data", "2026-12-23"))).contains("Nenhuma ação encontrada");
    }

    private static String chama(McpSyncClient cliente, String ferramenta, Map<String, Object> argumentos) {
        CallToolResult resultado = cliente.callTool(new CallToolRequest(ferramenta, argumentos));
        assertThat(resultado.isError()).isFalse();
        return ((TextContent) resultado.content().getFirst()).text();
    }
}
