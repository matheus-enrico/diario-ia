package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O que há dentro de um valor não pode travar a leitura dele, nem ficar à vista quando se repete fora dali. */
class MascaraValoresTests {

    private static final String SEGREDO = "Kz7&Qw9;" + "Xv8";
    private static final int LETRAS = 100_000;

    /** O tempo não pode quadruplicar quando o texto dobra. */
    @ParameterizedTest
    @ValueSource(strings = {"pwd=", "", "token=\""})
    void nomeRepetidoDentroDoValorNaoTrava(String comeco) {
        assertThat(milissegundos(comeco + "pwd".repeat(LETRAS / 3))).isLessThan(1000);
    }

    /** No exemplo, V são quebras de linha escritas com letras, barra e "n" ou "r", dentro do valor. */
    @ParameterizedTest
    @ValueSource(strings = {"senha=\"V\"", "--password 'V'", "{\"password\": \"V\"}", "curl -u \"ana:V\" x", "password='abc V'"})
    void quebrasDeLinhaEscritasComLetrasDentroDoValorNaoTravam(String forma) {
        for (String quebra : new String[] {"\\n", "\\r"}) {
            assertThat(milissegundos(forma.replace("V", "a" + quebra.repeat(LETRAS / 2)))).as(quebra).isLessThan(500);
        }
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
    void segredoDeListaRepetidoForaDelaTambemSome(String forma) {
        assertThat(esconde(forma.replace("V", SEGREDO))).doesNotContain("Kz7", "Qw9", "Xv8");
    }

    private static long milissegundos(String texto) {
        var processador = ManagementFactory.getThreadMXBean();
        long antes = processador.getCurrentThreadCpuTime();
        esconde(texto);
        return (processador.getCurrentThreadCpuTime() - antes) / 1_000_000;
    }

    private static String esconde(String texto) {
        return TextoSeguro.de(new TextoCru(texto)).valor();
    }
}
