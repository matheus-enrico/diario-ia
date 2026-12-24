package com.exemplo.app.controller.mcp;

import static java.util.stream.Collectors.toMap;

import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import io.modelcontextprotocol.spec.McpSchema.ToolAnnotations;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Oferece as ferramentas em /mcp. */
@Configuration
class ServidorMcp {

    @Bean
    List<SyncToolSpecification> ferramentas(List<Ferramenta> ferramentas, RespostaMcp resposta) {
        return ferramentas.stream().map(ferramenta -> new SyncToolSpecification(anuncio(ferramenta), (contexto, pedido) ->
                resposta.responde(ferramenta.nome(), () ->
                        ferramenta.responde(Argumentos.de(pedido.arguments(), ferramenta.parametros()))))).toList();
    }

    private static Tool anuncio(Ferramenta ferramenta) {
        List<Ferramenta.Parametro> parametros = ferramenta.parametros();
        return Tool.builder(ferramenta.nome(), Map.of("type", "object",
                        "properties", parametros.stream().collect(toMap(Ferramenta.Parametro::nome,
                                parametro -> Map.of("type", "string", "description", parametro.descricao()))),
                        "required", parametros.stream().filter(Ferramenta.Parametro::obrigatorio)
                                .map(Ferramenta.Parametro::nome).toList(),
                        "additionalProperties", false))
                .title(ferramenta.titulo())
                .description(ferramenta.descricao() + " " + RespostaMcp.AVISO)
                .annotations(ToolAnnotations.builder().title(ferramenta.titulo()).readOnlyHint(true).destructiveHint(false)
                        .idempotentHint(true).openWorldHint(false).build())
                .build();
    }
}
