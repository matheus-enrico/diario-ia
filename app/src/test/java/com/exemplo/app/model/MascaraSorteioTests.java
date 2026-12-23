package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Combina forma, nome, aspas, valor, o que vem depois e lugar. O texto esperado vem do sorteio, e não da máscara. */
class MascaraSorteioTests {

    private static final int SORTEIOS = 200_000;
    /** Faltam as minúsculas sem as quais não se escreve um comando conhecido: em "ab;ls x", o "ls" ficaria à vista. */
    private static final String LETRAS = "bghjkltvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private static final List<String> ANTES_DO_NOME = List.of("", "DB_", "minha-", "x_", "spring.datasource.", "app.");
    private static final List<String> NOMES = List.of("senha", "password", "passwd", "pwd", "secret", "token", "api_key", "apikey",
            "access_key", "private_key", "client_secret", "credential", "PASSWORD", "Senha", "apiKey");
    private static final List<String> DEPOIS_DO_NOME = List.of("", "s", "_prod", "-novo", ".github", ".prod.eu", "2", ".x-y");
    /** N é o nome, e V, o valor com as aspas dele. */
    private static final List<String> COM_NOME = List.of("N=V", "N:V", "N: V", "N = V", "N : V", "N := V", "--N=V", "--N V", "'N': V",
            "\"N\": V", "\"N\":V", "\"N\" => V", "cfg[\"N\"] = V");
    private static final List<String> SEM_NOME = List.of("Authorization: Bearer V", "authorization: Basic V",
            "curl -u ana:V", "curl -sSu ana:V", "curl --user ana:V", "curl -uana:V", "curl -d 'usa docker' -u ana:V",
            "curl https://x.exemplo && docker ps && curl --user=ana:V");
    private static final List<String> DEPOIS_DO_VALOR = List.of("", " ", "\n", " && mvn test", "&&mvn test", "; rm -rf build",
            ";rm -rf build", " | tee saida", "|tee saida", " & ls", "||ls", "\nmvn test", " e segue a frase", ", e segue", ".", ") ls",
            " meu-comando x");
    private static final List<String> ANTES = List.of("", "cd /home/ana && ", "echo oi; ", "cat > a <<'FIM'\n", "  ", "o valor é ", "(",
            "linha 1\n\tlinha 2 ", "https://x.exemplo:8080/a?b=c ");

    @Test
    void escondeSoOValorEmQualquerCombinacao() {
        long inicio = System.nanoTime();
        for (int i = 0; i < SORTEIOS; i++) {
            long semente = inicio + i;
            Random acaso = new Random(semente);
            boolean comNome = acaso.nextInt(4) > 0;
            String forma = um(acaso, comNome ? COM_NOME : SEM_NOME)
                    .replace("N", um(acaso, ANTES_DO_NOME) + um(acaso, NOMES) + um(acaso, DEPOIS_DO_NOME));
            String aspas = um(acaso, List.of("", "'", "\"", "\\\""));
            String valor = aspas.isEmpty() ? semAspas(acaso) : entreAspas(acaso, aspas);
            String moldura = um(acaso, ANTES) + forma.replace("V", aspas + "\0" + aspas) + um(acaso, DEPOIS_DO_VALOR);
            // Aspas com barra só existem dentro de outro texto entre aspas.
            moldura = aspas.length() == 2 ? "sh -c \"" + moldura + "\"" : moldura;

            String cru = moldura.replace("\0", valor);
            assertThat(TextoSeguro.de(new TextoCru(cru)).valor()).as("semente %d, texto: %s", semente, cru)
                    .isEqualTo(moldura.replace("\0", "[OCULTO]"));
        }
    }

    /**
     * Um valor que o terminal ou uma frase leriam inteiro. Separador só no meio de letras e sem parecer outro campo; nas
     * pontas, letra ou número, porque a pontuação do fim é da frase.
     */
    private static String semAspas(Random acaso) {
        String comeco = um(acaso, List.of("", "", "", "{", "[", "{!@#", "$", "!", "/", "%", "+"));
        StringBuilder valor = new StringBuilder(comeco).append(letras(acaso));
        for (int i = acaso.nextInt(4); i > 0; i--) {
            valor.append(um(acaso, List.of(
                            ";", "&", "|", ",", "!", "@", "#", "$", "%", "^", "*", "+", "-", "_", "/", "?", ".", "~", "(", "}")))
                    .append(letras(acaso));
        }
        return valor.toString();
    }

    /** Entre aspas cabe tudo, até as próprias aspas, se tiverem uma barra a mais. */
    private static String entreAspas(Random acaso, String aspas) {
        StringBuilder valor = new StringBuilder(letras(acaso));
        String escapada = aspas.length() == 2 ? "\\\\\\\"" : "\\" + aspas;
        for (int i = acaso.nextInt(6); i > 0; i--) {
            valor.append(um(acaso, List.of(
                            " ", ";", " && ", "; ", "|", ",", "]", "[", "{", "}", "=", ": ", "\n", "&x=", escapada, "#", "/")))
                    .append(letras(acaso));
        }
        return valor.toString();
    }

    private static String letras(Random acaso) {
        StringBuilder letras = new StringBuilder();
        for (int i = 1 + acaso.nextInt(8); i > 0; i--) {
            letras.append(LETRAS.charAt(acaso.nextInt(LETRAS.length())));
        }
        return letras.toString();
    }

    private static String um(Random acaso, List<String> opcoes) {
        return opcoes.get(acaso.nextInt(opcoes.size()));
    }
}
