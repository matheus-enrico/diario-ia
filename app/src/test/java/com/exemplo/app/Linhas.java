package com.exemplo.app;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Linhas de registro inventadas, no formato da seção 6 do SPEC. */
public final class Linhas {

    private static final Pattern CONTROLE = Pattern.compile("\\p{Cntrl}");

    private Linhas() {
    }

    /** Uma linha da IA com um bloco tool_use para cada código. Pasta nula é linha sem cwd. */
    public static String acoes(String sessao, String pasta, String hora, String... codigos) {
        return daIa(sessao, pasta, hora, false, codigos);
    }

    public static String acoesDeSubagente(String sessao, String pasta, String hora, String... codigos) {
        return daIa(sessao, pasta, hora, true, codigos);
    }

    /** Uma linha da IA com os blocos dados, feitos por {@link #bloco}. */
    public static String comBlocos(String sessao, String pasta, String hora, boolean subagente, List<String> blocos) {
        return linha("assistant", sessao, pasta, hora, subagente, "[" + String.join(",", blocos) + "]");
    }

    public static String bloco(String codigo, String ferramenta, String campo, String valor) {
        return """
                {"type":"tool_use","id":"%s","name":"%s","input":{"%s":"%s"}}"""
                .formatted(codigo, json(ferramenta), campo, json(valor));
    }

    /** O bloco de um Edit, com o texto que sai e o que entra. */
    public static String edicao(String codigo, String arquivo, String antes, String depois) {
        return """
                {"type":"tool_use","id":"%s","name":"Edit","input":{"file_path":"%s","old_string":"%s","new_string":"%s"}}"""
                .formatted(codigo, json(arquivo), json(antes), json(depois));
    }

    /** O bloco de um Write, com o conteúdo do arquivo. */
    public static String gravacao(String codigo, String arquivo, String conteudo) {
        return """
                {"type":"tool_use","id":"%s","name":"Write","input":{"file_path":"%s","content":"%s"}}"""
                .formatted(codigo, json(arquivo), json(conteudo));
    }

    /** Uma linha da IA com uma ação só, da ferramenta dada e com um campo de entrada. */
    public static String uso(String sessao, String pasta, String hora, String codigo, String ferramenta, String campo,
            String valor) {
        return comBlocos(sessao, pasta, hora, false, List.of(bloco(codigo, ferramenta, campo, valor)));
    }

    /** O resultado de uma ação que deu certo, como o Claude Code grava: sem dizer que não houve erro. */
    public static String deuCerto(String sessao, String hora, String codigo) {
        return retorno(sessao, hora, codigo, "\"content\":\"ok\"", null);
    }

    public static String criou(String sessao, String hora, String codigo) {
        return retorno(sessao, hora, codigo, "\"content\":\"ok\"", "{\"type\":\"create\",\"filePath\":\"/x\"}");
    }

    public static String falhou(String sessao, String hora, String codigo) {
        return retorno(sessao, hora, codigo, "\"is_error\":true,\"content\":\"Exit code 1\"", "\"Error: Exit code 1\"");
    }

    public static String recusada(String sessao, String hora, String codigo) {
        return retorno(sessao, hora, codigo, "\"is_error\":true,\"content\":\"The user doesn't want to proceed with this\"",
                "\"User rejected tool use\"");
    }

    /** Uma linha com o resultado de uma ação. Os campos do bloco e o toolUseResult, que pode ser nulo, vêm em JSON. */
    public static String retorno(String sessao, String hora, String codigo, String campos, String resultado) {
        String linha = linha("user", sessao, null, hora, false, """
                [{"type":"tool_result","tool_use_id":"%s",%s}]""".formatted(codigo, campos));
        return resultado == null ? linha
                : linha.replaceFirst("\"message\":", Matcher.quoteReplacement("\"toolUseResult\":" + resultado + ",\"message\":"));
    }

    /** Uma linha escrita pela pessoa: não tem ação, mas diz a pasta da sessão. */
    public static String fala(String sessao, String pasta, String hora) {
        return linha("user", sessao, pasta, hora, false, "\"o login falha\"");
    }

    /** Uma mensagem da pessoa ("user") ou da IA ("assistant"), com o código e o texto dela. */
    public static String mensagem(String tipo, String sessao, String pasta, String hora, String codigo, String texto) {
        return mensagem(tipo, sessao, pasta, hora, codigo, texto, "");
    }

    /** @param extra outros campos da linha, em JSON e com a vírgula no fim */
    public static String mensagem(String tipo, String sessao, String pasta, String hora, String codigo, String texto,
            String extra) {
        return linha(tipo, sessao, pasta, hora, false, "\"" + json(texto) + "\"")
                .replaceFirst("\"uuid\":\"u\",", Matcher.quoteReplacement("\"uuid\":\"" + codigo + "\"," + extra));
    }

    private static String daIa(String sessao, String pasta, String hora, boolean subagente, String... codigos) {
        String blocos = Arrays.stream(codigos)
                .map(codigo -> """
                        {"type":"tool_use","id":"%s","name":"Bash","input":{"command":"npm start"}}""".formatted(codigo))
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
        String pronto = texto.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
        return CONTROLE.matcher(pronto).replaceAll(letra -> "\\\\u%04x".formatted((int) letra.group().charAt(0)));
    }
}
