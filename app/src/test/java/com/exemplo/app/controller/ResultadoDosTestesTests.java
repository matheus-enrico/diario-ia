package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.retorno;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Se os testes passaram, mesmo quando o comando escondeu o código de saída deles. Nas saídas, "⏎" é uma quebra de linha. */
class ResultadoDosTestesTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final String HORA = DIA + "T14:30:00.000Z";
    private static final String CERTO = "[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0";

    @ParameterizedTest
    @ValueSource(strings = {"mvn test | tail", "mvn test; ls", "mvn test || true", "mvn test\\nls"})
    void comSeparadorQueEscondeOResultadoSoSaiDoResumo(String comando) throws Exception {
        assertThat(resultado(comando, true, CERTO)).isEqualTo("passou");
        assertThat(resultado(comando, false, "Tests run: 12, Failures: 1, Errors: 0, Skipped: 0")).isEqualTo("falhou");
        assertThat(resultado(comando, false, "ok")).isEqualTo("resultado desconhecido");
        assertThat(resultado(comando, true, "Exit code 1")).isEqualTo("resultado desconhecido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mvn test", "mvn test && ls", "cd a; mvn test"})
    void noFimOuSeguidoSoDeEComercialValeOCodigoDeSaida(String comando) throws Exception {
        assertThat(resultado(comando, true, CERTO)).isEqualTo("falhou");
        assertThat(resultado(comando, false, "Tests run: 12, Failures: 1, Errors: 0, Skipped: 0")).isEqualTo("passou");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
            "passou # [INFO] Results:⏎[INFO] ⏎[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 1⏎[INFO] BUILD SUCCESS",
            "falhou # [ERROR] Tests run: 12, Failures: 1, Errors: 0, Skipped: 0⏎[INFO] BUILD FAILURE",
            "falhou # [ERROR] Tests run: 3, Failures: 0, Errors: 2, Skipped: 0, Time elapsed: 0.1 s <<< FAILURE! -- in a.B",
            "falhou # [INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0⏎[ERROR] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0",
            "passou # > Task :test⏎⏎BUILD SUCCESSFUL in 1m 3s⏎4 actionable tasks: 4 executed",
            "falhou # 12 tests completed, 1 failed⏎⏎FAILURE: Build failed with an exception.⏎⏎BUILD FAILED in 3s",
            "falhou # BUILD FAILED in 812ms",
            "passou # Test Suites: 2 passed, 2 total⏎Tests:       1 skipped, 11 passed, 12 total⏎Snapshots:   0 total",
            "falhou # Test Suites: 1 failed, 1 passed, 2 total⏎Tests:       1 failed, 11 passed, 12 total",
            "passou #  Test Files  2 passed (2)⏎      Tests  12 passed (12)⏎   Duration  1.2s",
            "falhou #  Test Files  1 failed | 1 passed (2)⏎      Tests  1 failed | 11 passed (12)",
            "passou # ======= 12 passed, 1 warning in 0.12s =======",
            "passou # 12 passed in 65.10s (0:01:05)",
            "falhou # FAILED a.py::test_b - assert 1⏎=== 1 failed, 11 passed in 0.12s ===",
            "falhou # 1 error in 0.50s",
            "passou # ok  \\texemplo.com/a\\t0.012s⏎ok  \\texemplo.com/b\\t(cached)",
            "falhou # --- FAIL: TestSoma (0.00s)⏎FAIL⏎FAIL\\texemplo.com/a\\t0.012s⏎ok  \\texemplo.com/b\\t0.01s",
            "falhou # FAIL\\texemplo.com/a [build failed]",
            "passou # \\u001b[32m[INFO]\\u001b[0m Tests run: 12, Failures: 0, Errors: 0, Skipped: 0\\r⏎"})
    void oResumoDeCadaFerramentaEReconhecido(String esperado, String saida) throws Exception {
        assertThat(resultado("mvn test | tail", false, saida.replace("⏎", "\\n"))).isEqualTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"o texto diz 0 failures e 12 passed no meio de uma frase", "should print Tests run: 3, Failures: 0, Errors: 0, Skipped: 0",
            "Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 era o esperado", "ok", "ok a.B passou", "PASS src/a.test.js", "BUILD SUCCESSFUL",
            "se der BUILD SUCCESSFUL in 3s, siga", "12 passed", "Tests: 12 passed", "test_12 passed in 0.10s", "1 failed attempts, 11 passed",
            "[INFO] BUILD SUCCESS", "[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.1 s -- in a.B",
            "[INFO] Tests run: 0, Failures: 0, Errors: 0, Skipped: 0", "FAIL src/a.test.js", "no tests ran in 0.01s", ""})
    void textoQueSoPareceResumoNaoEngana(String saida) throws Exception {
        assertThat(resultado("mvn test | tail", false, saida)).isEqualTo("resultado desconhecido");
    }

    @Test
    void osDetalhesMostramOResultadoDescobertoEASaidaNaoEGuardada() throws Exception {
        String unica = "palavraunica" + "7391";
        escreve("s1.jsonl",
                uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "rm -rf a; mvn test | tail"),
                retorno("s1", HORA, "toolu_1", "\"content\":[{\"type\":\"text\",\"text\":\"" + unica + "\"},{\"type\":\"text\",\"text\":\""
                        + unica + "\\nTests run: 2, Failures: 1, Errors: 0, Skipped: 0\\n" + unica + "\"}]",
                        "{\"stdout\":\"" + unica + "\"}"),
                uso("s1", LOJA, HORA, "toolu_2", "Bash", "command", "mvn test | tail"), recusada("s1", HORA, "toolu_2"));
        rodada.executa();

        PaginaLida.Bloco bloco = dia(DIA).blocos().getFirst();
        assertThat(bloco.frases()).contains("Rodou os testes 1 vez: falhou", "Apagou 1 vez");
        assertThat(PaginaLida.de(pagina(bloco.linhas().getFirst().endereco())).textos("acao"))
                .contains("14:30 rodou testes rm -rf a; mvn test | tail falha");
        assertThat(PaginaLida.de(pagina(bloco.linhas().get(1).endereco())).textos("acao"))
                .containsExactly("14:30 apagou rm -rf a; mvn test | tail sucesso");
        for (Path arquivo : arquivosDoBanco()) {
            assertThat(new String(Files.readAllBytes(arquivo), StandardCharsets.ISO_8859_1).contains(unica)).isFalse();
        }
    }

    @Test
    void duasCopiasDoResultadoDaoNoMesmoEmQualquerOrdem() throws Exception {
        List<String> copias = List.of(comSaida("toolu_1", false, CERTO), comSaida("toolu_1", false, "ok"),
                comSaida("toolu_1", false, "Tests run: 2, Failures: 1, Errors: 0, Skipped: 0"));
        for (List<String> ordem : List.of(copias, copias.reversed())) {
            comecaVazio();
            escreve("s0.jsonl", ordem.toArray(String[]::new));
            escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "mvn test | tail"));
            rodada.executa();
            assertThat(dia(DIA).resumo()).containsExactly("loja-api: Rodou os testes 1 vez: falhou");
        }
    }

    /** O que a página diz de um comando de testes, dado como terminou e a saída, os dois já escritos em JSON. */
    private String resultado(String comando, boolean erro, String saida) throws Exception {
        comecaVazio();
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", comando.replace("\\n", "\n")), comSaida("toolu_1", erro, saida));
        rodada.executa();
        String frase = dia(DIA).blocos().getFirst().frases().getFirst();
        assertThat(frase).startsWith("Rodou os testes 1 vez: ");
        return frase.substring("Rodou os testes 1 vez: ".length());
    }

    private static String comSaida(String codigo, boolean erro, String saida) {
        return retorno("s1", HORA, codigo, "\"is_error\":" + erro + ",\"content\":\"" + saida + "\"", null);
    }
}
