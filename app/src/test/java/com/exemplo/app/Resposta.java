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

/** A resposta de um pedido escrito à mão: os clientes prontos não deixam trocar o Host nem mandar um pedido torto. */
public record Resposta(int codigo, Map<String, List<String>> cabecalhos, String corpo) {

    public static Resposta de(int porta, String metodo, String caminho, String... cabecalhos) throws IOException {
        String pedido = metodo + " " + caminho + " HTTP/1.0\r\n"
                + Arrays.stream(cabecalhos).map(linha -> linha + "\r\n").collect(Collectors.joining()) + "\r\n";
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
