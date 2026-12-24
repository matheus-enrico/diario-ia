package com.exemplo.app.client.claudecode;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Retorno;
import com.exemplo.app.model.SaidaDeTestes;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Como terminaram as ações, contado nas linhas que o Claude Code grava como se fossem da pessoa. */
final class TradutorDeRetornos {

    private static final List<String> RECUSAS = List.of("The user doesn't want to proceed", "Permission");

    private TradutorDeRetornos() {
    }

    static List<Retorno> retornos(JsonNode blocos, JsonNode extra) throws LinhaInvalida {
        List<JsonNode> achados = new ArrayList<>();
        for (JsonNode bloco : blocos) {
            if ("tool_result".equals(bloco.path("type").asString(""))) {
                achados.add(bloco);
            }
        }
        List<Retorno> retornos = new ArrayList<>();
        for (JsonNode bloco : achados) {
            boolean emSegundoPlano = extra.hasNonNull("backgroundTaskId");
            // Os dados extras são da linha inteira: com vários resultados nela, não dá para saber de qual são.
            boolean criou = achados.size() == 1 && "create".equals(extra.path("type").asString(""));
            retornos.add(new Retorno(Campos.identificador(bloco.path("tool_use_id")), resultado(bloco, emSegundoPlano), criou,
                    SaidaDeTestes.resultado(texto(bloco.path("content"))).orElse(null)));
        }
        return retornos;
    }

    private static Resultado resultado(JsonNode bloco, boolean emSegundoPlano) {
        boolean erro = bloco.path("is_error").asBoolean(false);
        if (erro && RECUSAS.stream().anyMatch(texto(bloco.path("content"))::startsWith)) {
            return Resultado.NAO_EXECUTADA;
        }
        if (emSegundoPlano) {
            return Resultado.DESCONHECIDO;
        }
        return erro ? Resultado.FALHA : Resultado.SUCESSO;
    }

    private static String texto(JsonNode conteudo) {
        return conteudo.isArray()
                ? conteudo.valueStream().map(parte -> parte.path("text").asString("")).collect(joining("\n"))
                : conteudo.asString("");
    }
}
