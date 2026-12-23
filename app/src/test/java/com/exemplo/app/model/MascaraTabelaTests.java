package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tudo o que docs/DECISOES.md exige da troca, uma vez cada: forma da seção 4.3 do SPEC x onde ela está escrita x aspas em
 * volta x posição x o que vem depois. Não há sorte aqui: o que falhar falha sempre.
 *
 * <p>Nas listas, o § é o segredo, o ¤ são aspas, que valem uma vez como duplas e outra como simples, N é um nome e F é uma
 * forma inteira.
 */
class MascaraTabelaTests {

    private static final String SEGREDO = "Inventado" + "91abc";
    private static final String SEGUINTE = "mvn test";
    private static final List<String> NOMES = List.of("senha", "password", "passwd", "pwd", "secret", "token", "api_key", "apikey",
            "access_key", "private_key", "client_secret", "credential", "DB_PASSWORD", "apiKey", "X-Api-Key");

    private static final List<String> COM_NOME = List.of("N=§", "N: §", "N:§", "--N=§", "--N §");
    private static final List<String> SEM_NOME = List.of("curl -" + "u ana:§", "curl --user ana:§ x", "curl -sS" + "u ana:§ x",
            "Authorization: Bearer §", "Authorization: Basic §", "https://ana:§@servidor", "postgresql://ana:§@servidor:5432/loja",
            "https://ana.silva:§@10.0.0.5/@pacote/x",
            "-----BEGIN PRIVATE" + " KEY-----\n-----END X-----\n§\n-----END PRIVATE" + " KEY-----");
    /** Onde cabe qualquer forma sem aspas próprias. */
    private static final List<String> LUGARES = List.of("F", "echo ¤F¤", "echo ¤a F¤", "{¤x¤: ¤F¤}", "{¤x¤:¤F¤,¤y¤:1}",
            "{\n  ¤x¤: ¤F¤,\n  ¤y¤: 1\n}",
            "[¤a¤, ¤F¤]", "(¤F¤ ¤b¤)", "{¤F¤, ¤b¤}", "[\n  ¤F¤,\n  ¤b¤\n]", "x: ¤F¤", "¤x¤: ¤F¤", "x:\n  - ¤F¤\n  - b", "x:\n  - F\n  - b",
            "x: |\n  F\ny: 1", "¤x¤: >\n  F\ny: 1");

    private static final List<String> COM_NOME_E_ASPAS = List.of("N=¤§¤", "N: ¤§¤", "N=¤§ c d¤", "--N=¤§¤", "--N ¤§¤", "¤--N¤ ¤§¤",
            "{¤N¤: ¤§¤}", "{¤N¤:¤§¤,¤x¤:1}", "{\n  ¤N¤: ¤§¤,\n  ¤x¤: 1\n}", "{¤N¤:\n  ¤§¤}", "{¤N:prod¤: ¤§¤}", "{¤N do banco¤: ¤§¤}",
            "{¤Ns¤: [¤§¤, ¤outro¤]}", "{¤Ns¤:[¤§¤],¤x¤:1}", "{¤Ns¤: [\n  ¤§¤,\n  ¤outro¤\n]}", "[¤mysql¤, ¤--N¤, ¤§¤]",
            "[\n  ¤--N¤,\n  ¤§¤\n]",
            "N=[§, outro]", "N=[¤§¤, ¤outro¤]", "N=(§ outro)", "N=(¤§¤ ¤outro¤)", "N={§}", "N={¤§¤, ¤outro¤}", "N: [§]",
            "N=[\n  ¤§¤,\n  ¤outro¤\n]",
            "N={abc}&§", "N=(abc);§", "N={sha256}:§", "N=[abc].§", "N={abc}¤§¤", "N=[a]]§", "N=(a),§");
    /** Aqui o N é o nome com ou sem aspas. */
    private static final List<String> YAML = List.of("N: §", "N: ¤§¤", "N:\n  - §\n  - outro", "N:\n  - ¤§¤\n  - ¤outro¤",
            "N:\n- ¤outro¤\n- ¤§¤",
            "N: |\n  §", "N: >\n  §", "N: |-\n  ¤§¤", "N: >-\n  outra linha\n\n  §", "N: | # nota\n  §", "N:\n  §", "N:\n  ¤§¤",
            "N: # nota\n  §",
            "N:\n# nota\n  §", "N: |\n  a\n# nota\n  §", "N: !!str §", "N: &pw §", "a:\n  N: |\n    §\n  b: 1", "a:\n  - N: §\n  - b",
            "N: [¤§¤, b]",
            "N: [\n  ¤§¤\n]");
    private static final List<String> ITENS = List.of("- --N\n- §", "- N=§\n- b", "- ¤N¤=§ ¤c d¤", "x:\n  - ¤--N¤\n  - ¤§¤");
    private static final List<String> SEM_NOME_E_COM_ASPAS = List.of("curl -" + "u ¤ana:§¤ x", "curl ¤-" + "u¤ ¤ana:§¤ x",
            "curl --user=¤ana:§¤ x",
            "curl -H ¤Authorization: Bearer §¤ x", "curl -H ¤Authorization: Basic §¤ x", "{¤Authorization¤: ¤Bearer §¤}",
            "{¤Authorization¤:¤Basic §¤,¤x¤:1}", "{\n  ¤Authorization¤: ¤Bearer §¤\n}", "(¤Authorization¤, ¤Bearer §¤)",
            "¤Authorization¤: Bearer §",
            "Authorization: ¤Bearer §¤", "Authorization: |\n  Bearer §", "[¤curl¤, ¤-" + "u¤, ¤ana:§¤]",
            "[\n  ¤curl¤,\n  ¤--user¤,\n  ¤ana:§¤\n]",
            "- curl\n- -" + "u\n- ana:§", "x:\n  - ¤curl¤\n  - ¤-" + "u¤\n  - ¤ana:§¤");
    /** Estas se reconhecem sozinhas, sem nome nem mais nada em volta. */
    private static final List<String> CHAVES = List.of("sk" + "-" + SEGREDO, "gh" + "p_" + SEGREDO, "gh" + "o_" + SEGREDO, "gh" + "s_" +
            SEGREDO,
            "github_" + "pat_" + SEGREDO, "gl" + "pat-" + SEGREDO, "np" + "m_" + SEGREDO, "AK" + "IAINVENTADO91ABCX", "AI" + "za" + SEGREDO,
            "xox" + "b-" + SEGREDO, "xox" + "p-" + SEGREDO, "ey" + "J1.ey" + "J2." + SEGREDO);

    private static final List<String> ANTES = List.of("", "cd /home/ana && ", "o valor é ", "versao: 2\n");
    /** Dentro destas aspas há um comando, e o que vem depois da forma é outro, que tem de continuar à vista. */
    private static final List<String> COMANDOS = List.of("sh -c 'F'", "sh -c \"F\"", "bash -lc 'x F'", "bash -lc \"x F\"");

    private final List<String> falhas = new ArrayList<>();
    private String segredo = SEGREDO;
    private int casos;

    @Test
    void nenhumaCombinacaoExigidaVaza() {
        for (String nome : NOMES) {
            COM_NOME.forEach(forma -> confereNosLugares(forma.replace("N", nome)));
            Stream.concat(COM_NOME_E_ASPAS.stream(), ITENS.stream()).forEach(forma -> confereComAspas(forma.replace("N", nome)));
            for (String chave : List.of(nome, "¤" + nome + "¤")) {
                YAML.forEach(forma -> confereComAspas(forma.replace("N", chave)));
            }
        }
        SEM_NOME.forEach(this::confereNosLugares);
        SEM_NOME_E_COM_ASPAS.forEach(this::confereComAspas);
        for (String chave : CHAVES) {
            segredo = chave;
            confereNosLugares("§");
        }

        assertThat(falhas).as("%d de %d casos", falhas.size(), casos).isEmpty();
        assertThat(casos).isGreaterThan(300_000);
    }

    private void confereNosLugares(String forma) {
        LUGARES.forEach(lugar -> confereComAspas(lugar.replace("F", forma.replace("\n", lugar.contains("  F") ? "\n  " : "\n"))));
    }

    private void confereComAspas(String forma) {
        for (String aspas : forma.contains("¤") ? List.of("\"", "'") : List.of("")) {
            String texto = forma.replace("¤", aspas);
            ANTES.forEach(antes -> confereComDepois(antes + texto, "", ""));
            confereComDepois(texto, "'", "'");
            confereComDepois(texto, "echo \"", "\"");
            confereComDepois(texto, "cat > a <<'FIM'\n", "\nFIM");
            for (String comando : COMANDOS) {
                confereDentro(texto, comando);
            }
        }
    }

    /** O que vem depois está fora das aspas em volta. */
    private void confereComDepois(String texto, String abre, String fecha) {
        String inteiro = abre + escapa(texto, abre.endsWith("\n") ? "" : fecha) + fecha;
        confere(inteiro, false);
        // Numa linha de YAML, o que vem na mesma linha ainda é do valor.
        boolean linhas = texto.matches("(?s).*\n.*|- .*") && fecha.isEmpty() || fecha.startsWith("\n");
        for (String separa : linhas ? List.of("\n") : List.of(" && ", "; ", "\n")) {
            confere(inteiro + separa + SEGUINTE, true);
            confere(inteiro + separa + "echo §", false);
        }
        confere("echo §; " + inteiro, false);
    }

    private void confereDentro(String texto, String comando) {
        String aspas = comando.substring(comando.length() - 1);
        confere(comando.replace("F", escapa(texto, aspas)), false);
        for (String separa : texto.matches("(?s).*\n.*|- .*") ? List.of("\n") : List.of(" && ", "; ", "\n")) {
            confere(comando.replace("F", escapa(texto + separa + SEGUINTE, aspas)), true);
            confere(comando.replace("F", escapa(texto, aspas)) + separa + SEGUINTE + " §", true);
        }
    }

    /** O texto como se escreve no terminal entre aspas daquele tipo. */
    private static String escapa(String texto, String aspas) {
        return switch (aspas) {
            case "'" -> texto.replace("'", "'\\''");
            case "\"" -> texto.replace("\\", "\\\\").replace("\"", "\\\"");
            default -> texto;
        };
    }

    private void confere(String texto, boolean seguinteAVista) {
        casos++;
        String limpo = TextoSeguro.de(new TextoCru(texto.replace("§", segredo))).valor();
        boolean engoliu = seguinteAVista && !limpo.contains(SEGUINTE);
        if (limpo.contains(segredo) || engoliu) {
            falhas.add((engoliu ? "engoliu " : "vazou ") + texto + " -> " + limpo);
        }
    }
}
