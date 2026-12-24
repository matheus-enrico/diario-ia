package com.exemplo.app;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * O que o servidor MCP respondeu, pela rede, a uma chamada de ferramenta.
 *
 * @param corpo a resposta HTTP inteira, sem os cabeçalhos
 */
public record RespostaDoMcp(String texto, boolean erro, String corpo) {

    private static final JsonMapper JSON = new JsonMapper();

    /** Os argumentos em pares: "palavras", "login", "projeto", "loja-api". */
    public static RespostaDoMcp de(int porta, String ferramenta, String... argumentos) throws IOException {
        Map<String, Object> campos = new LinkedHashMap<>();
        for (int i = 0; i < argumentos.length; i += 2) {
            campos.put(argumentos[i], argumentos[i + 1]);
        }
        return de(porta, ferramenta, JSON.writeValueAsString(campos));
    }

    /** Com os argumentos já em JSON. */
    public static RespostaDoMcp de(int porta, String ferramenta, String argumentos) throws IOException {
        Resposta resposta = crua(porta, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"" + ferramenta
                + "\",\"arguments\":" + argumentos + "}}");
        JsonNode resultado = JSON.readTree(resposta.corpo()).path("result");
        if (resposta.codigo() != 200 || resultado.isMissingNode()) {
            throw new AssertionError("resposta inesperada: " + resposta);
        }
        return new RespostaDoMcp(resultado.path("content").path(0).path("text").asString(), resultado.path("isError").asBoolean(),
                resposta.corpo());
    }

    /** Um pedido com este corpo, seja JSON ou não. */
    public static Resposta crua(int porta, String corpo, String... cabecalhos) throws IOException {
        return Resposta.comCorpo(porta, "/mcp", corpo, cabecalhos.length > 0 ? cabecalhos : new String[] {"Host: localhost"});
    }

    /** O valor da primeira linha que começa com este nome: "Sessão". */
    public Optional<String> valor(String nome) {
        return texto.lines().filter(linha -> linha.startsWith(nome + ": ")).findFirst().map(linha -> linha.substring(nome.length() + 2));
    }

    /** Cada trecho ou mensagem, sem o começo da resposta. */
    public List<RespostaDoMcp> partes(String primeiraLinha) {
        return Arrays.stream(texto.split("\n\n(?=" + primeiraLinha + ")")).skip(1)
                .map(parte -> new RespostaDoMcp(parte, erro, corpo)).toList();
    }

    /** O que vem depois da linha "Trecho:" ou "Texto:". */
    public String conteudo() {
        return texto.split("\n(Trecho|Texto):\n", 2)[1];
    }
}
