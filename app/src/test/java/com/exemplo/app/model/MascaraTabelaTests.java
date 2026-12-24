package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Cada forma da seção 4.3 do SPEC, escrita de cada jeito. Nos casos simples, só o valor sai e o resto fica. Nos difíceis, que
 * são aspas dentro de aspas, YAML de várias linhas e lista, o texto inteiro some. Não há sorte aqui: o que falhar falha sempre.
 *
 * <p>Nas listas, o § é o segredo, o ¤ são aspas, que valem uma vez como duplas e outra como simples, e N é um nome.
 */
class MascaraTabelaTests {

    private static final String SEGREDO = "Inventado" + "91abc";
    private static final String O = "[OCULTO]";
    private static final List<String> NOMES = List.of("senha", "password", "passwd", "pwd", "secret", "token", "api_key", "apikey",
            "access_key", "private_key", "client_secret", "credential", "DB_PASSWORD", "apiKey", "X-Api-Key");

    private static final List<String> SIMPLES = List.of("N=§", "N: §", "N:§", "--N=§", "--N §", "N=¤§¤", "N: ¤§¤", "--N=¤§¤", "--N ¤§¤",
            "¤--N¤ ¤§¤", "¤--N=§¤", "{¤N¤: ¤§¤}", "{¤N¤:¤§¤,¤x¤:1}", "{¤N¤:\n  ¤§¤}", "{¤N:prod¤: ¤§¤}", "{¤N do banco¤: ¤§¤}",
            "cfg[¤N¤] = ¤§¤", "echo ¤N=§¤", "echo ¤a N: §¤", "docker run -e ¤N=§¤ x", "curl -H ¤N: §¤ x", "**N:** §", "**N**: §",
            "_N_: §");
    private static final List<String> SIMPLES_SEM_NOME = List.of("curl -" + "u ana:§", "curl --user ana:§ x", "curl -sS" + "u ana:§ x",
            "curl -" + "u ¤ana:§¤ x", "curl ¤-" + "u¤ ¤ana:§¤ x", "curl --user=¤ana:§¤ x", "Authorization: Bearer §",
            "Authorization: Basic §", "¤Authorization¤: Bearer §", "Authorization: ¤Bearer §¤", "curl -H ¤Authorization: Bearer §¤ x", "{¤Authorization¤: ¤Bearer §¤}",
            "{¤Authorization¤:¤Basic §¤,¤x¤:1}", "https://ana:§@servidor", "psql ¤postgresql://ana:§@servidor:5432/loja¤");

    private static final List<String> LISTAS = List.of(
            "{\n  ¤N¤: ¤§¤,\n  ¤x¤: 1\n}",
            "{¤Ns¤: [¤§¤, ¤outro¤]}", "{¤Ns¤:[¤§¤],¤x¤:1}", "{¤Ns¤: [\n  ¤§¤,\n  ¤outro¤\n]}", "[¤mysql¤, ¤--N¤, ¤§¤]",
            "[\n  ¤--N¤,\n  ¤§¤\n]",
            "N=[§, outro]", "N=[¤§¤, ¤outro¤]", "N=(§ outro)", "N=(¤§¤ ¤outro¤)", "N={§}", "N={¤§¤, ¤outro¤}", "N: [§]",
            "N=[\n  ¤§¤,\n  ¤outro¤\n]",
            "N={abc}&§", "N=(abc);§", "N={sha256}:§", "N=[abc].§", "N={abc}¤§¤", "N=[a]]§", "N=(a),§");
    /** Aqui o N é o nome com ou sem aspas. */
    private static final List<String> YAML = List.of("N:\n  - §\n  - outro", "N:\n  - ¤§¤\n  - ¤outro¤",
            "N:\n- ¤outro¤\n- ¤§¤",
            "N: |\n  §", "N: >\n  §", "N: |-\n  ¤§¤", "N: >-\n  outra linha\n\n  §", "N: | # nota\n  §", "N:\n  §", "N:\n  ¤§¤",
            "N: # nota\n  §",
            "N:\n# nota\n  §", "N: |\n  a\n# nota\n  §", "N: !!str §", "N: &pw §", "a:\n  N: |\n    §\n  b: 1", "a:\n  - N: §\n  - b",
            "N: [¤§¤, b]",
            "N: [\n  ¤§¤\n]");
    private static final List<String> ITENS = List.of("- --N\n- §", "- N=§\n- b", "- ¤N¤=§ ¤c d¤", "x:\n  - ¤--N¤\n  - ¤§¤");
    private static final List<String> DIFICEIS_SEM_NOME = List.of("{\n  ¤Authorization¤: ¤Bearer §¤\n}", "(¤Authorization¤, ¤Bearer §¤)",
            "Authorization: |\n  Bearer §", "[¤curl¤, ¤-" + "u¤, ¤ana:§¤]",
            "[\n  ¤curl¤,\n  ¤--user¤,\n  ¤ana:§¤\n]",
            "- curl\n- -" + "u\n- ana:§", "x:\n  - ¤curl¤\n  - ¤-" + "u¤\n  - ¤ana:§¤");
    /** Estas se reconhecem sozinhas, sem nome nem mais nada em volta. */
    private static final List<String> CHAVES = List.of("sk" + "-" + SEGREDO, "gh" + "p_" + SEGREDO, "gh" + "o_" + SEGREDO, "gh" + "s_" +
            SEGREDO,
            "github_" + "pat_" + SEGREDO, "gl" + "pat-" + SEGREDO, "np" + "m_" + SEGREDO, "AK" + "IAINVENTADO91ABCX", "AI" + "za" + SEGREDO,
            "xox" + "b-" + SEGREDO, "xox" + "p-" + SEGREDO, "ey" + "J1.ey" + "J2." + SEGREDO);

    private static final List<String> ANTES = List.of("", "cd /home/ana && ", "o valor é ", "echo §; ");
    private static final List<String> DEPOIS = List.of("", " && mvn test", "; mvn test", " | tee a", " && echo §");
    /** Outra coisa no mesmo texto que já o faz difícil: aspas dentro de aspas, aspas escapadas, lista e YAML. */
    private static final List<String> VIZINHOS = List.of("echo \"it's\"; ", "echo \\\"; ", "echo [a, b]; ", "x=(a b); ", "a: 1\nb: 2\n",
            "lista:\n- a\n- b\n", "{\n  \"a\": 1\n}\n");
    /** Dentro destas aspas há um comando, que é simples se não tiver outras aspas. */
    private static final List<String> COMANDOS = List.of("sh -c 'F'", "sh -c \"F\"", "bash -lc 'x F'", "bash -lc \"x F\"");

    private final List<String> falhas = new ArrayList<>();
    /** Recebe também cada texto da tabela, ainda com o §, e o segredo dele. */
    BiConsumer<String, String> aCadaCaso = (texto, segredo) -> { };
    private int casos;

    @Test
    void nosCasosSimplesSoOValorSai() {
        paraCadaSimples((forma, segredo) -> {
            for (String antes : ANTES) {
                for (String depois : DEPOIS) {
                    confere(antes + forma + depois, segredo, false);
                }
            }
            if (!forma.matches("(?s).*[\"'].*")) {
                COMANDOS.forEach(comando -> confere(comando.replace("F", forma + " && mvn test"), segredo, false));
            }
        });
        mostraFalhas();
    }

    @Test
    void nosCasosDificeisOTextoInteiroSome() {
        paraCadaSimples((forma, segredo) -> {
            VIZINHOS.forEach(vizinho -> confere(vizinho + forma, segredo, true));
            if (forma.matches("(?s).*[\"'].*")) {
                confereDentro(forma, segredo);
            }
        });
        for (String nome : NOMES) {
            Stream.concat(LISTAS.stream(), ITENS.stream()).forEach(forma -> confereDificil(forma.replace("N", nome)));
            YAML.forEach(forma -> confereDificil(forma.replace("N", nome)));
            YAML.forEach(forma -> confereDificil(forma.replace("N", "¤" + nome + "¤")));
        }
        DIFICEIS_SEM_NOME.forEach(this::confereDificil);
        mostraFalhas();
    }

    private void paraCadaSimples(BiConsumer<String, String> confere) {
        for (String nome : NOMES) {
            SIMPLES.forEach(forma -> comCadaAspas(forma.replace("N", nome), texto -> confere.accept(texto, SEGREDO)));
        }
        SIMPLES_SEM_NOME.forEach(forma -> comCadaAspas(forma, texto -> confere.accept(texto, SEGREDO)));
        CHAVES.forEach(chave -> List.of("§", "echo ¤§¤", "x: §")
                .forEach(forma -> comCadaAspas(forma, texto -> confere.accept(texto, chave))));
    }

    private static void comCadaAspas(String forma, Consumer<String> usa) {
        (forma.contains("¤") ? List.of("\"", "'") : List.of("")).forEach(aspas -> usa.accept(forma.replace("¤", aspas)));
    }

    private void confereDificil(String forma) {
        comCadaAspas(forma, texto -> {
            for (String antes : List.of("", "cat > a <<'FIM'\n", "echo §\n")) {
                confere(antes + texto, SEGREDO, true);
                confere(antes + texto + "\nmvn test §", SEGREDO, true);
            }
            confereDentro(texto, SEGREDO);
        });
    }

    private void confereDentro(String texto, String segredo) {
        for (String comando : COMANDOS) {
            boolean simples = comando.endsWith("'");
            String dentro = simples ? texto.replace("'", "'\\''") : texto.replace("\\", "\\\\").replace("\"", "\\\"");
            confere(comando.replace("F", dentro), segredo, true);
            confere("if true; then\n    " + comando.replace("F", dentro) + " && echo §\nfi", segredo, true);
        }
    }

    private void confere(String texto, String segredo, boolean dificil) {
        casos++;
        aCadaCaso.accept(texto, segredo);
        String limpo = TextoSeguro.de(new TextoCru(texto.replace("§", segredo))).valor();
        if (!limpo.equals(dificil ? O : texto.replace("§", O))) {
            falhas.add(texto + " -> " + limpo);
        }
    }

    private void mostraFalhas() {
        assertThat(falhas).as("%d de %d casos", falhas.size(), casos).isEmpty();
        assertThat(casos).isGreaterThan(5_000);
    }
}
