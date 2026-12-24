package com.exemplo.app.config;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.ErrorCodes;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCResponse.JSONRPCError;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/** O que sai do servidor MCP quando um pedido não chega a nenhuma ferramenta. */
@Configuration
class McpConfig {

    /** A biblioteca responde com a exceção inteira ou com a mensagem dela, que traz pilha e conteúdo do pedido. */
    @Bean
    static BeanPostProcessor errosSemDetalheInterno() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String nome) {
                return bean instanceof JsonMapper json ? json.rebuild().addModule(new SimpleModule("erros-sem-detalhe")
                        .addSerializer(Throwable.class, new DeExcecao()).addSerializer(JSONRPCError.class, new DeErro())).build() : bean;
            }
        };
    }

    /** As ferramentas conferem o que recebem, com frases nossas: as da biblioteca são em inglês e repetem o pedido. */
    @Bean
    McpServerCustomizer<McpServer.StatelessSyncSpecification> semValidacaoDaBiblioteca() {
        return servidor -> servidor.validateToolInputs(false);
    }

    private static final class DeErro extends ValueSerializer<JSONRPCError> {

        @Override
        public void serialize(JSONRPCError erro, JsonGenerator saida, SerializationContext contexto) {
            escreve(erro.code(), saida);
        }
    }

    /** O corpo inteiro da resposta. O pedido não foi entendido, então não há número dele para repetir. */
    private static final class DeExcecao extends ValueSerializer<Throwable> {

        @Override
        public void serialize(Throwable erro, JsonGenerator saida, SerializationContext contexto) {
            saida.writeStartObject();
            saida.writeStringProperty("jsonrpc", "2.0");
            saida.writeNullProperty("id");
            saida.writeName("error");
            escreve(erro instanceof McpError mcp && mcp.getJsonRpcError() != null ? mcp.getJsonRpcError().code()
                    : ErrorCodes.INTERNAL_ERROR, saida);
            saida.writeEndObject();
        }
    }

    private static void escreve(int codigo, JsonGenerator saida) {
        saida.writeStartObject();
        saida.writeNumberProperty("code", codigo);
        saida.writeStringProperty("message", switch (codigo) {
            case ErrorCodes.PARSE_ERROR, ErrorCodes.INVALID_REQUEST -> "O pedido não foi entendido. Envie uma mensagem JSON-RPC 2.0 do MCP.";
            case ErrorCodes.METHOD_NOT_FOUND -> "O diário não tem esse método.";
            case ErrorCodes.INVALID_PARAMS -> "O diário não tem essa ferramenta, ou os parâmetros vieram no formato errado.";
            default -> "O diário não conseguiu atender o pedido. Confira o formato dele e tente de novo.";
        });
        saida.writeEndObject();
    }
}
