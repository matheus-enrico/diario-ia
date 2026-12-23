package com.exemplo.app;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Linhas de registro inventadas, no formato da seção 6 do SPEC. */
public final class Linhas {

    private Linhas() {
    }

    /** Uma linha da IA com um bloco tool_use para cada código. Pasta nula é linha sem cwd. */
    public static String acoes(String sessao, String pasta, String hora, String... codigos) {
        return daIa(sessao, pasta, hora, false, codigos);
    }

    public static String acoesDeSubagente(String sessao, String pasta, String hora, String... codigos) {
        return daIa(sessao, pasta, hora, true, codigos);
    }

    /** Uma linha da IA com uma ação só, da ferramenta dada e com um campo de entrada. */
    public static String uso(String sessao, String pasta, String hora, String codigo, String ferramenta, String campo,
            String valor) {
        return linha("assistant", sessao, pasta, hora, false, """
                [{"type":"tool_use","id":"%s","name":"%s","input":{"%s":"%s"}}]"""
                .formatted(codigo, json(ferramenta), campo, json(valor)));
    }

    /** Uma linha escrita pela pessoa: não tem ação, mas diz a pasta da sessão. */
    public static String fala(String sessao, String pasta, String hora) {
        return linha("user", sessao, pasta, hora, false, "\"o login falha\"");
    }

    private static String daIa(String sessao, String pasta, String hora, boolean subagente, String... codigos) {
        String blocos = Arrays.stream(codigos)
                .map(codigo -> """
                        {"type":"tool_use","id":"%s","name":"Bash","input":{"command":"mvn test"}}""".formatted(codigo))
                .collect(Collectors.joining(",", "[{\"type\":\"text\",\"text\":\"Vou fazer.\"},", "]"));
        return linha("assistant", sessao, pasta, hora, subagente, blocos.replace(",]", "]"));
    }

    private static String linha(String tipo, String sessao, String pasta, String hora, boolean subagente,
            String conteudo) {
        String cwd = pasta == null ? "" : "\"cwd\":\"%s\",".formatted(json(pasta));
        return """
                {"type":"%s","uuid":"u","sessionId":"%s",%s"timestamp":"%s","isSidechain":%s,\
                "message":{"role":"%s","content":%s}}""".formatted(tipo, sessao, cwd, hora, subagente, tipo, conteudo);
    }

    private static String json(String texto) {
        return texto.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
