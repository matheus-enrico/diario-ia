package com.exemplo.app;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A resposta de um pedido escrito à mão: os clientes prontos não deixam trocar o Host nem mandar um pedido torto. */
public record Resposta(int codigo, Map<String, List<String>> cabecalhos, String corpo) {

    public static Resposta de(int porta, String metodo, String caminho, String... cabecalhos) throws IOException {
        return envia(porta, "HTTP/1.0", metodo, caminho, "", cabecalhos);
    }

    public static Resposta deHttp11(int porta, String metodo, String caminho, String... cabecalhos) throws IOException {
        return envia(porta, "HTTP/1.1", metodo, caminho, "", cabecalhos);
    }

    /** Um POST de JSON, como o de um cliente MCP. */
    public static Resposta comCorpo(int porta, String caminho, String corpo, String... cabecalhos) throws IOException {
        return envia(porta, "HTTP/1.0", "POST", caminho, corpo, Stream.concat(Arrays.stream(cabecalhos), Stream.of(
                "Content-Type: application/json", "Accept: application/json, text/event-stream",
                "Content-Length: " + corpo.getBytes(StandardCharsets.UTF_8).length)).toArray(String[]::new));
    }

    private static Resposta envia(int porta, String versao, String metodo, String caminho, String corpo,
            String... cabecalhos)
            throws IOException {
        String pedido = metodo + " " + caminho + " " + versao + "\r\n"
                + Arrays.stream(cabecalhos).map(linha -> linha + "\r\n").collect(Collectors.joining())
                + (versao.equals("HTTP/1.1") ? "Connection: close\r\n" : "") + "\r\n" + corpo;
        try (Socket conexao = new Socket()) {
            conexao.connect(new InetSocketAddress("127.0.0.1", porta), 5000);
            conexao.setSoTimeout(20_000);
            conexao.getOutputStream().write(pedido.getBytes(StandardCharsets.UTF_8));
            return separa(new String(conexao.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static Resposta separa(String tudo) {
        int fim = tudo.indexOf("\r\n\r\n");
        String[] topo = tudo.substring(0, fim).split("\r\n");
        Map<String, List<String>> cabecalhos = Arrays.stream(topo).skip(1).map(linha -> linha.split(": ?", 2))
                .collect(Collectors.groupingBy(par -> par[0], () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                        Collectors.mapping(par -> par[1], Collectors.toList())));
        return new Resposta(Integer.parseInt(topo[0].split(" ")[1]), cabecalhos, tudo.substring(fim + 4));
    }
}
