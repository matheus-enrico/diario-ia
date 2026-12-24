package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Textos de 4 MB feitos para travar: o tempo tem de crescer com o tamanho, e não com o quadrado dele. Conta o tempo de
 * processador de cada caso, que não muda com o que mais a máquina estiver fazendo.
 * Cada caso tem o seu limite: o da classe só precisa caber todos.
 */
@Order(Integer.MAX_VALUE)
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class MascaraHostilTests {

    private static final int QUATRO_MB = 4 * 1024 * 1024;
    private static final Duration LIMITE = Duration.ofSeconds(5);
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
    void mascaraAguentaTextoHostil() throws InterruptedException {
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
                "5\" \"pwd: \" ", "it's", "$'", "it's 'pwd: ' ", "-u\"a\"", "-u\"-u ", "-u 'a \"", "-u$(a", "-u`a", "\\\"pwd: \\\"",
                "- --pwd\n", "[--pwd, ", "authorization-", "eyJ-", "eyJa.b",
                "npm_a", "npm_a1b2c3_", "https://a:8080/", "https://a:80@", "pwd=\\\"a\\\\\\\"", "\"pwd='a ", "x -",
                "pwd: | # a\n ", "pwd: | # a\n  a\n", "pwd: #", "pwd: | # ", "pwd: | ", "pwd:\n ",
                "pwd:\n pwd:\n", "- pwd=a\n", "- --pwd\n- a\n", "- - ",
                "\"a&pwd=", "\"a&pwd=\" ", "a pwd=a \"", "&pwd=", "curl docker ", "curl sudo docker ", ";docker ", "\\curl.exe ", "pwd={a ",
                "pwd=(a\n", "pwd={}", "\"pwd\":\n", "\"Authorization\",\n", "://a:@ ", "://a:@",
                "\"pwd: # a\" ", "\"pwd: #a\" ", "pwd: #a ", "pwd::a", "\"pwd\": |\n", "pwd:\n#\n", "#pwd:\n", "'\\''", "'pwd='\\''a",
            "'pwd='\\''a'\\'' ",
                "'\\", "'\\''pwd=a ", "sh -c 'pwd=a' ", "sh -c \"pwd=a ", "sh ", "\\n", "pwd:\\n- ", "\"a&pwd=a&pwd=", "pwd=a&", "pwd=(a);",
                "pwd: a ", "pwd: a | ", "pwd a ", "pwd a =", "pwd, a", "pwd {", "\"pwd\" { a", "pwd\n\n", "pwd=a if ", "pwd=a, ", "pwd=\n", "pwd=a\n",
                "curl;", "curl\n", "curl\n-", "curl (", "curl \"$(", "curl a'b ", "curl 'a' ",
                "pwd: !!a ", "pwd: &a ", "\"pwd:a", "credential={\"a\":", "credential={\"a\":\"b\"} ", "-----BEGIN PRIVATE" +
            " KEY-----a-----END "));
        List<Caso> casos = new ArrayList<>();
        for (String pedaco : hostis.stream().distinct().toList()) {
            casos.add(new Caso(pedaco, () -> pedaco.repeat(QUATRO_MB / pedaco.length())));
        }
        confere(casos);
    }

    /** Separado do de cima só para cada um caber no prazo da classe numa máquina lenta. */
    @Test
    void mascaraAguentaTextoHostilDepoisDeUmComeco() throws InterruptedException {
        List<Caso> casos = new ArrayList<>();
        for (String pedaco : List.of("a", ";a", "\";", "\"a", "\\", "'\"", "[", "(", "{", "]", ",", "a\n", "&rm ", "{\"",
                "pwd", "pwd=", "pwd ")) {
            for (String comeco : List.of("senha=", "pwd=", "senha=\"", "senha: [\"", "\"senha=")) {
                casos.add(new Caso(comeco + pedaco, () -> comeco + pedaco.repeat(QUATRO_MB / pedaco.length())));
            }
        }
        for (String pedaco : List.of(" ", "\n", "\\n", "\\\n", "'\\''", "\\\"", "${a}", "\"\"", "a1b2c3d4 ", "pwd:, ", "a}")) {
            for (String comeco : List.of("pwd:", "\"pwd:", "--pwd ", "\"pwd\"", "curl -u ", "credential={\"a\":", "://a:")) {
                casos.add(new Caso(comeco + pedaco, () -> comeco + pedaco.repeat(QUATRO_MB / pedaco.length()) + ":@"));
            }
        }
        confere(casos);
    }

    @Test
    void mascaraAguentaAspasERepeticoesFeitasParaTravar() throws InterruptedException {
        // Nas repetições, cinquenta segredos quase iguais ao texto inteiro: a pior busca.
        confere(List.of(
                new Caso("aspas cada vez mais fundas", () -> IntStream.range(1, 2800)
                        .mapToObj(i -> "senha=" + "\\".repeat(i) + "\"\n").collect(Collectors.joining())),
                new Caso("listas que as aspas de fora cortam", () -> ("\"" + "pwd=[ ".repeat(1600) + "\" ").repeat(QUATRO_MB / 9602)),
                new Caso("repetições", () -> IntStream.range(10, 60).mapToObj(i -> "token=" + "a".repeat(20_000) + i + " ")
                        .collect(Collectors.joining()) + "a".repeat(QUATRO_MB - 50 * 20_010))));
    }

    /** Procurar as repetições de cada segredo custa uma volta pelo texto: com milhares deles diferentes, o tempo iria ao quadrado. */
    @Test
    void mascaraAguentaMilharesDeSegredosDiferentes() throws InterruptedException {
        List<Caso> casos = new ArrayList<>();
        for (String forma : List.of("token=a1b2c3d%07d ", "x --password a1b2c3d%07d\n", "https://ana:a1b2c3d%07d@h ", "gh" + "p_a1b2c3d%07d ",
                "curl -u ana:a1b2c3d%07d h\n")) {
            casos.add(new Caso(forma, () -> IntStream.range(0, QUATRO_MB / forma.formatted(0).length()).mapToObj(forma::formatted)
                    .collect(Collectors.joining())));
        }
        confere(casos);
    }

    /** O fim, lá longe, serve a todos os começos: cada um não pode procurar por ele de novo. */
    @Test
    void mascaraAguentaUmFimSoParaMuitosComecos() throws InterruptedException {
        String fim = "@\"'`]} -----END PRIVATE" + " KEY-----";
        List<Caso> casos = List.of("://a:", "://a:b", "://:1", "pwd=[\"", "pwd=[a", "pwd={\"", "pwd=\"\n", "pwd=\\\"\n", "curl -u \"a", "/-u",
                "/-uana", "curl(docker ", "pwd.", "authorization.", "credential={\"a\":", "\"pwd: #a", "'pwd='\\\\''a").stream()
                .map(pedaco -> new Caso(pedaco, () -> "curl " + pedaco.repeat(QUATRO_MB / pedaco.length()) + fim))
                .toList();
        confere(casos);
    }

    /**
     * Um comando entre aspas, com valores que têm aspas e valores que não têm: o fim das aspas de fora não pode ser procurado de
     * novo a cada um. O texto é menor que os outros só para a falha não demorar: a 4 MB, levaria mais de uma hora.
     */
    @Test
    void mascaraAguentaValoresComESemAspasDentroDeUmComando() throws InterruptedException {
        List<Caso> casos = new ArrayList<>();
        for (String pedaco : List.of("pwd=\"x\" pwd=x ", "--pwd \"x\" --pwd x ", "pwd: \"x\", pwd: x, ", "-u \"a:b\" -u a:b ")) {
            casos.add(new Caso("sh -c 'curl " + pedaco, () -> "sh -c 'curl " + pedaco.repeat(QUATRO_MB / 16 / pedaco.length()) + "'"));
        }
        confere(casos);
    }

    private record Caso(String nome, Supplier<String> texto) {

        @Override
        public String toString() {
            return nome;
        }
    }

    private static void confere(List<Caso> casos) throws InterruptedException {
        assertThat(PrimeiroLento.procura(casos, LIMITE, MascaraHostilTests::passaDoLimite, MascaraHostilTests::passaDoLimite))
                .as("caso que passou de %s de processador, medido sozinho", LIMITE).isEmpty();
    }

    private static boolean passaDoLimite(Caso caso) {
        String texto = caso.texto().get();
        long antes = PROCESSADOR.getCurrentThreadCpuTime();
        TextoSeguro.de(new TextoCru(texto));
        return PROCESSADOR.getCurrentThreadCpuTime() - antes >= LIMITE.toNanos();
    }
}
