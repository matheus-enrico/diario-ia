package com.exemplo.app.controller.mcp;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;

/** Uma ferramenta do servidor MCP, sobre os mesmos serviços das páginas. Todas só leem. */
interface Ferramenta {

    record Parametro(String nome, String descricao, boolean obrigatorio) {
    }

    String nome();

    String titulo();

    String descricao();

    List<Parametro> parametros();

    /** @throws PedidoErrado se quem chamou pode corrigir o pedido */
    CallToolResult responde(Argumentos argumentos);
}
