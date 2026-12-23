package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Textos de 4 MB feitos para travar: o tempo tem de crescer com o tamanho, e não com o quadrado dele. Conta o tempo de
 * processador de cada caso, que não muda com o que mais a máquina estiver fazendo.
 */
class MascaraHostilTests {

    private static final int QUATRO_MB = 4 * 1024 * 1024;
    private static final Duration LIMITE = Duration.ofSeconds(5);
    private static final Duration ESPERA = Duration.ofMillis(50);
    private static final ThreadMXBean PROCESSADOR = ManagementFactory.getThreadMXBean();

    /** Cada começo que algum padrão aceita. */
    private static final List<String> COMECOS = List.of("senha", "password", "passwd", "pwd", "secret", "token", "api_key", "api-key",
            "apikey", "access_key", "private_key", "client_secret", "credential",
            "--senha", "authorization", "authorization: bearer", "authorization: basic", "curl", "curl -u", "curl -uana:",
            "docker", "podman", "-u", "--user", "--proxy-user", "://", ":/", "://a:",
            "ghp_", "github_pat_", "glpat-", "xoxb-", "AKIA", "AIza", "sk-", "npm_", "eyJ", "eyJa.", "-----BEGIN ", "-----END ",
            "-----BEGIN PRIVATE" + " KEY-----");
    /** O que os padrões procuram logo depois de um começo. */
    private static final List<String> CONTINUACOES = List.of(
            "", ".", "/", " ", "=", ":", ": ", "-", ";", "=\"", "=\\\"", "\":", "=[", "=[\"",
            "={", "={\"", "[", "a1a1a1a1", "@", "\\", "\n", ",\"", ".a=", ":a ");

    @Test
    void mascaraAguentaTextoHostil() {
        List<String> hostis = new ArrayList<>();
        for (int i = 0; i < COMECOS.size(); i++) {
            hostis.add(COMECOS.get(i));
            hostis.add(COMECOS.get(i) + ".");
            hostis.add(COMECOS.get(i) + "/");
        }
        // Os nomes passam todos pelo mesmo caminho: um de cada tipo basta para as outras continuações.
        for (String comeco : List.of("pwd", "authorization", "curl -u")) {
            CONTINUACOES.forEach(continuacao -> hostis.add(comeco + continuacao));
        }
        hostis.addAll(List.of(
                "a", "\\", "\"", "'", ";", "&a", ";a.", " ", "=", "a1a1a1a1", "\n", "\";", "pwd='\\", "pwd:[a ", "pwd=a\";",
                "--pwd ", "--pwd \"", "--pwd\",\"", "pwd=['\"]\n", "pwd=[\"a\" ",
                "pwd=[\n", "pwd: [[\"", "/-u", "docker;curl ", "curl;docker ", "curl '; docker ",
                "pwd[a]", "pwd[pwd]", "pwd]", "\"pwd a",
                "pwd:\n- ", "pwd:\n- a\n", "pwd: |\n a\n", "pwd: |\n", "-d \"pwd=a", "-d \"pwd=a\" ",
                "\\'a", "'a\\'", "x'a", "pwd=a'b\n", "curl -4u",
                "$(", "\"$(", "$(pwd=a \"", "pwd=(", "pwd=(a ", "pwd={\"", "setHeader(\"Authorization\", \"", "curl -u ana:\"",
                "- --pwd\n", "[--pwd, ", "authorization-", "eyJ-", "eyJa.b",
                "npm_a", "npm_a1b2c3_", "https://a:8080/", "https://a:80@", "pwd=\\\"a\\\\\\\"", "\"pwd='a ", "x -",
                "pwd: | # a\n ", "pwd: | # a\n  a\n", "pwd: #", "pwd: | # ", "pwd: | ", "pwd:\n ",
                "pwd:\n pwd:\n", "- pwd=a\n", "- --pwd\n- a\n", "- - ",
                "\"a&pwd=", "\"a&pwd=\" ", "a pwd=a \"", "&pwd=", "curl docker ", "curl sudo docker ", ";docker ", "\\curl.exe ", "pwd={a ",
                "pwd=(a\n", "pwd={}", "\"pwd\":\n", "\"Authorization\",\n", "://a:@ ", "://a:@",
                "\"pwd: # a\" ", "\"pwd: #a\" ", "pwd: #a ", "pwd::a", "\"pwd\": |\n", "pwd:\n#\n", "#pwd:\n", "'\\''", "'pwd='\\''a",
            "'pwd='\\''a'\\'' ",
                "'\\", "'\\''pwd=a ", "sh -c 'pwd=a' ", "sh -c \"pwd=a ", "sh ", "\\n", "pwd:\\n- ", "\"a&pwd=a&pwd=", "pwd=a&", "pwd=(a);",
                "pwd: !!a ", "pwd: &a ", "\"pwd:a", "credential={\"a\":", "credential={\"a\":\"b\"} ", "-----BEGIN PRIVATE" +
            " KEY-----a-----END "));
        hostis.parallelStream().forEach(pedaco -> confere(pedaco, pedaco.repeat(QUATRO_MB / pedaco.length())));
        List.of("a", ";a", "\";", "\"a", "\\", "'\"", "[", "(", "{", "]", ",", "a\n", "&rm ", "{\"").parallelStream().forEach(pedaco -> {
            String resto = pedaco.repeat(QUATRO_MB / pedaco.length());
            for (String comeco : List.of("senha=", "senha=\"", "senha: [\"", "\"senha=")) {
                confere(comeco + pedaco, comeco + resto);
            }
        });
    }

    @Test
    void mascaraAguentaAspasERepeticoesFeitasParaTravar() {
        confere("aspas cada vez mais fundas", IntStream.range(1, 2800)
                .mapToObj(i -> "senha=" + "\\".repeat(i) + "\"\n").collect(Collectors.joining()));
        confere("listas que as aspas de fora cortam", ("\"" + "pwd=[ ".repeat(1600) + "\" ").repeat(QUATRO_MB / 9602));
        // Cinquenta segredos quase iguais ao texto inteiro: a pior busca de repetições.
        confere("repetições", IntStream.range(10, 60).mapToObj(i -> "token=" + "a".repeat(20_000) + i + " ")
                .collect(Collectors.joining()) + "a".repeat(QUATRO_MB - 50 * 20_010));
    }

    /** O fim, lá longe, serve a todos os começos: cada um não pode procurar por ele de novo. */
    @Test
    void mascaraAguentaUmFimSoParaMuitosComecos() {
        String fim = "@\"'`]} -----END PRIVATE" + " KEY-----";
        List.of("://a:", "://a:b", "://:1", "pwd=[\"", "pwd=[a", "pwd={\"", "pwd=\"\n", "pwd=\\\"\n", "curl -u \"a", "/-u", "/-uana",
                "curl(docker ", "pwd.", "authorization.",
                "credential={\"a\":", "\"pwd: #a", "'pwd='\\\\''a").parallelStream()
                .forEach(pedaco -> confere(pedaco, "curl " + pedaco.repeat(QUATRO_MB / pedaco.length()) + fim));
    }

    private static void confere(String nome, String texto) {
        FutureTask<Long> caso = new FutureTask<>(() -> {
            TextoSeguro.de(new TextoCru(texto));
            return PROCESSADOR.getCurrentThreadCpuTime();
        });
        Thread linha = Thread.ofPlatform().daemon().start(caso);
        try {
            // Sem olhar de tempos em tempos, um caso que não acaba nunca prenderia a suíte.
            while (!linha.join(ESPERA)) {
                confereTempo(nome, PROCESSADOR.getThreadCpuTime(linha.threadId()));
            }
            confereTempo(nome, caso.get());
        } catch (InterruptedException | ExecutionException falha) {
            throw new IllegalStateException(nome, falha);
        }
    }

    private static void confereTempo(String nome, long nanos) {
        assertThat(Duration.ofNanos(Math.max(0, nanos))).as(nome).isLessThan(LIMITE);
    }
}
