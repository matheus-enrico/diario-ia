package com.exemplo.app.leitura;

import static org.assertj.core.api.Assertions.assertThat;
import static com.exemplo.app.Linhas.uso;

import com.exemplo.app.TesteDoDiario;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Erros achados na revisão da #7, nas combinações exigidas em docs/DECISOES.md. O ⏎ é a quebra de linha. */
class RevisaoDaMascaraTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";

    @ParameterizedTest
    @ValueSource(strings = {
            "if true; then⏎    echo '\"senha\": |⏎  V' > a.yml⏎fi",
            "if true; then⏎    echo \"\\\"senha\\\": >⏎  V\" > a.yml⏎fi",
            "if true; then⏎    echo '\"senha\":⏎  V' > a.yml⏎fi",
            "if true; then⏎    echo '- senha: |⏎    V' > a.yml⏎fi",
            "if true; then⏎    echo '- senhas:⏎  - V' > a.yml⏎fi"})
    void yamlEntreAspasEmLinhaRecuadaNaoVaza(String comando) throws Exception {
        assertThat(guardado(comando.replace("V", "Inventado" + "91abc"))).doesNotContain("Inventado" + "91abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "PASSWORD=ab\\\"cd npm start && mvn test",
            "PASSWORD=ab\\\"cd && mvn test",
            "sh -c 'PASSWORD=ab\\\"cd npm start && mvn test'",
            "sh -c \"PASSWORD=ab\\\\\\\"cd npm start && mvn test\"",
            "sh -c \"PASSWORD=ab\\\\\\\"cd && mvn test\"",
            "sh -c \"mysql --password ab\\\\\\\"cd loja; mvn test\"",
            "bash -lc \"curl -u ana:ab\\\\\\\"cd x; mvn test\""})
    void valorSemAspasComAspaNoMeioNaoEngoleOComandoSeguinte(String comando) throws Exception {
        assertThat(guardado(comando)).contains("mvn test").doesNotContain("ab\\", "cd ");
    }

    private String guardado(String comando) throws Exception {
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", comando.replace("⏎", "\n")));
        rodada.executa();
        return banco.sql("SELECT detalhe FROM acao").query(String.class).single();
    }
}
