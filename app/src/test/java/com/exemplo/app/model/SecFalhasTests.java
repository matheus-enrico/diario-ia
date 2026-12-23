package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** SEC: as falhas achadas na revisão da #7. */
class SecFalhasTests {

    private static final String V = "Kz7&Qw9;" + "Xv8";

    private static String m(String t) {
        return TextoSeguro.de(new TextoCru(t)).valor();
    }

    private static long ms(String t) {
        var cpu = ManagementFactory.getThreadMXBean();
        long a = cpu.getCurrentThreadCpuTime();
        m(t);
        return (cpu.getCurrentThreadCpuTime() - a) / 1_000_000;
    }

    /** O tempo não pode quadruplicar quando o texto dobra. */
    @Test
    void nomeRepetidoDentroDoValorNaoTrava() throws Exception {
        m("pwd=" + "pwd".repeat(1000));
        StringBuilder s = new StringBuilder();
        for (String c : List.of("pwd=", "", "token=\"")) {
            for (int n : List.of(25_000, 50_000, 100_000)) {
                s.append("'").append(c).append("' + pwd.repeat, ").append(n).append(" letras: ").append(ms(c + "pwd".repeat(n / 3))).append(" ms\n");
            }
        }
        Files.writeString(Path.of("/tmp/e.log"), s);
        assertThat(ms("pwd=" + "pwd".repeat(100_000 / 3))).as(s.toString()).isLessThan(1000);
    }

    /** O segredo de uma lista, repetido depois, também some. */
    @ParameterizedTest
    @ValueSource(strings = {
            "TOKENS=(\"V\" \"b\"); echo 'V'",
            "{\"tokens\": [\"V\"]}\necho 'V'",
            "curl -d '{\"tokens\": [\"V\"]}' x && echo 'V'",
            "curl -d '{\"tokens\":[\"V\",\"b\"]}' x; echo 'V'",
            "echo 'tokens=[\"V\"]' && echo 'V'",
            "echo \"tokens=[\\\"V\\\"]\" && echo 'V'",
            "sh -c 'TOKENS=(\"V\" \"b\")' && echo 'V'",
            "sh -c \"TOKENS=(\\\"V\\\" \\\"b\\\")\" && echo 'V'",
            "curl -d '{\"token\": \"V\"}' x && echo 'V'"})
    void segredoDeListaRepetidoSome(String forma) {
        assertThat(m(forma.replace("V", V))).doesNotContain("Kz7", "Qw9", "Xv8");
    }
}
