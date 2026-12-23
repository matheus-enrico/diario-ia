package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Combina forma, nome, aspas, valor, o que vem depois, lugar e quantos comandos há em volta. O texto esperado vem do sorteio,
 * e não da máscara: as mesmas mudanças são feitas no texto com o segredo e no texto já com [OCULTO].
 */
class MascaraSorteioTests {

    private static final int SORTEIOS = 200_000;
    /** Faltam as minúsculas sem as quais não se escreve um comando conhecido: em "ab;ls x", o "ls" ficaria à vista. O P faria "PWD". */
    private static final String LETRAS = "bghjkltvwxyzABCDEFGHIJKLMNOQRSTUVWXYZ0123456789";

    private static final List<String> ANTES_DO_NOME = List.of("", "DB_", "minha-", "x_", "spring.datasource.", "app.");
    private static final List<String> NOMES = List.of("senha", "password", "passwd", "pwd", "secret", "token", "api_key", "apikey",
            "access_key", "private_key", "client_secret", "credential", "PASSWORD", "Senha", "apiKey");
    private static final List<String> DEPOIS_DO_NOME = List.of("", "s", "_prod", "-novo", ".github", ".prod.eu", "2", ".x-y");
    /**
     * N é o nome, V, o valor com as aspas dele, T e I, um texto que está todo entre as aspas duplas ou simples da forma, U, a
     * senha de um endereço, L, uma lista, M, uma lista com o segredo que se repete em Q, e Y, o resto de uma linha.
     */
    private static final List<String> COM_NOME = List.of(
            "N=V", "N:V", "N: V", "N = V", "N : V", "N := V", "'N': V", "\"N\": V", "\"N\":V",
            "\"N\" => V", "\"N\":\n  \"T\"", "\"N do banco\": V",
            "--N=V", "--N V", "-N V", "\"--N\" V", "'--N' V", "\"--N\"=V", "--N \\\n  V", "\"--N=T\"", "docker run -e \"N=T\"",
            "[\"x\", \"--N\", \"T\"]", "a:\n  - --N\n  - \"T\"",
            "cfg[\"N\"] = V", "cfg['N']=V", "cfg[N]=V", "env[N]: V", "cfg[N][0]=V", "N[prod]=V", "([N]=V [b]=c)", "N[]=V",
            "a%5BN%5D=V", "{\"env\": [\"N=T\", \"X=1\"]}", "N ?= V",
            "N: L", "\"N\": L", "'N': L", "N=L", "cfg[N] = L", "{\"a\": 1, \"N\": L, \"b\": [2]}", "N:\n  - V\n  - V\nb: c",
            "N=M; echo Q", "N: M\nb: Q", "{\"N\": M, \"b\": \"Q\"}", "echo Q; N = M",
            "kubectl create secret generic s --from-literal=\"N=T\"", "docker build --build-arg='N=I' x", "curl --header=\"N: T\" x",
            "curl -H 'N: I' x", "curl -d \"a=1&N=T\" x", "curl 'https://x.exemplo/?a=b c&N=I'", "\"Server=x;N=T\"",
            "'Server=x y;N=I'", "-var=\"N=T\"", "\"N: T\"", "echo 'N=I' b", "echo \"  N=T\"",
            "\"N\": |\n    Y\nb: c", "'N':\n    - Y\n    - \"T\"\nb: c", "{\"N:prod\": \"T\"}", "{\"N\":L,\"b\":1}",
            "N: |\n    Y\nb: c", "N: | # nota\n    Y\n    Y\nb: c", "N: >-\n    Y\n\n    Y\nb: c", "N: !!str |2\n    Y\nb: c",
            "N:\n    Y\nb: c", "\"N\":\n    Y\nb: c", "N:\n    - Y\n    - Y\nb: c", "a:\n  N: |\n    Y\n      Y\n  b: c",
            "a:\n  - N: |\n      Y\n  - b", "a:\n  - --N\n  - Y\n  - b", "a:\n  - N=Y\n  - b");
    private static final List<String> SEM_NOME = List.of(
            "Authorization: Bearer V", "authorization: Basic V", "-H \"Authorization: Bearer T\"",
            "{\"Authorization\": \"Bearer T\"}", "curl -u ana:V", "curl -sSu ana:V", "curl --user ana:V", "curl -uana:V",
            "curl.exe -u ana:V", "x.setHeader(\"Authorization\", \"Bearer T\")", "curl -4u ana:V",
            "curl -s6u ana:V", "curl -4sSuana:V", "curl \"-u\" ana:V", "curl '-u' \"ana:T\"", "curl \"-u\" \"ana:T\"", "curl -u \"ana:T\"",
            "curl \"-uana:T\"", "curl \"--user=ana:T\"", "curl -u \"ana\":V", "curl -u \\\n ana:V", "[\"curl\", \"-u\", \"ana:T\"]",
            "curl -d 'usa docker' -u ana:V", "curl -d '; docker ' -u ana:V", "curl -d \"x\\\\\" -d \"; docker \" -u ana:V",
            "curl -d 'x\\' -d '; docker ' -u ana:V", "curl -d \"d'água\" -d '; docker ' -u ana:V",
            "curl -d \"usa curl\" -d \"; docker \" -u ana:V", "curl -d docker -u ana:V", "curl -o docker -d 'a podman b' -u ana:V",
            "C:/x\\curl.exe -u ana:V", "curl x; sudo docker run -u 1000:1000 b", "[\n  \"Authorization\",\n  \"Bearer T\"\n]",
            "psql postgresql://ana.silva:U@db.exemplo:5432/loja", "curl https://ana@x.exemplo:U@10.0.0.5/api",
            "https://ana:U@servidor.exemplo:8443/x", "'postgresql://ana:U@servidor/loja'", "\"redis://:U@servidor:6379\"",
            "curl https://ana:U@servidor.exemplo/x?y=z#w", "curl https://x.exemplo && docker run -u 1000:1000 b && curl --user=ana:V");
    private static final List<String> DEPOIS_DO_VALOR = List.of("", " ", "\n", " && mvn test", "&&mvn test", "; rm -rf build",
            ";rm -rf build", " | tee saida", "|tee saida", " & ls", "||ls", "\nmvn test", " e segue a frase", ", e segue", ".", ") ls",
            " meu-comando x", " \"a b\" 'c d'",
            " && docker run -u 1000:1000 imagem");
    private static final List<String> ANTES = List.of("", "cd /home/ana && ", "echo oi; ", "cat > a <<'FIM'\n", "  ", "o valor é ", "(",
            "linha 1\n\tlinha 2 ", "https://x.exemplo:8080/a?b=c ", "echo \"a b\" 'c d' && ", "d'água e ", "echo \"it's\"; ",
            "echo 'a\\' \"b\\\\\" ");

    @Test
    void escondeSoOValorEmQualquerCombinacao() {
        long inicio = System.nanoTime();
        for (int i = 0; i < SORTEIOS; i++) {
            confere(inicio + i);
        }
    }

    private static void confere(long semente) {
        Random acaso = new Random(semente);
        String forma = um(acaso, acaso.nextInt(4) > 0 ? COM_NOME : SEM_NOME)
                .replace("N", um(acaso, ANTES_DO_NOME) + um(acaso, NOMES) + um(acaso, DEPOIS_DO_NOME));
        String repetido = letras(acaso) + "x1" + letras(acaso) + "77xyz";
        // Às vezes todos os segredos são o mesmo, e ele se repete depois do comando.
        Optional<String> repete = Optional.of(repetido).filter(valor -> forma.matches("(?s).*[VTIUY].*") && acaso.nextInt(4) == 0);
        String antes = um(acaso, ANTES);
        Texto texto = new Texto(antes, antes);
        for (char letra : forma.toCharArray()) {
            texto = texto.mais(switch (letra) {
                case 'V' -> valor(acaso, repete);
                case 'T' -> new Texto(repete.orElse(entreAspas(acaso, "\"")), "[OCULTO]");
                case 'I' -> new Texto(repete.orElse(entreAspas(acaso, "'")), "[OCULTO]");
                case 'Y' -> new Texto(repete.orElse(linha(acaso)), "[OCULTO]");
                case 'M' -> new Texto(listaCom(acaso, repetido), "[OCULTO]");
                case 'Q' -> new Texto(repetido, "[OCULTO]");
                case 'U' -> new Texto(repete.orElse(deEndereco(acaso)), "[OCULTO]");
                case 'L' -> new Texto(lista(acaso), "[OCULTO]");
                default -> new Texto(String.valueOf(letra), String.valueOf(letra));
            });
        }
        String depois = um(acaso, DEPOIS_DO_VALOR);
        texto = texto.mais(new Texto(depois, depois));
        texto = repete.isPresent() ? texto.mais(new Texto("\necho " + repetido, "\necho [OCULTO]")) : texto;
        for (int nivel = acaso.nextInt(4); nivel > 1; nivel--) {
            boolean troca = acaso.nextInt(3) == 0 && !texto.cru().matches("(?s).*[()].*");
            texto = troca
                    ? new Texto("X=\"$(" + texto.cru() + ")\" b \"c d\"", "X=\"$(" + texto.esperado() + ")\" b \"c d\"")
                    : dentroDeOutroComando(acaso, texto);
        }
        assertThat(TextoSeguro.de(new TextoCru(texto.cru())).valor()).as("semente %d, texto: %s", semente, texto.cru())
                .isEqualTo(texto.esperado());
    }

    private record Texto(String cru, String esperado) {

        Texto mais(Texto outro) {
            return new Texto(cru + outro.cru, esperado + outro.esperado);
        }
    }

    private static Texto dentroDeOutroComando(Random acaso, Texto texto) {
        String comeco = um(acaso, List.of("sh -c ", "bash -lc ", "docker exec a sh -c "));
        String antes = um(acaso, List.of("", "x ", "cd a && "));
        // Dois '...' um dentro do outro não se escrevem à mão, e a barra que escapa dentro de '...' é de outras linguagens.
        if (acaso.nextBoolean() && !texto.cru().contains("\\'")) {
            return new Texto(comeco + entreSimples(antes + texto.cru()), comeco + entreSimples(antes + texto.esperado()));
        }
        return new Texto(comeco + entreDuplas(antes + texto.cru()), comeco + entreDuplas(antes + texto.esperado()));
    }

    private static String entreSimples(String texto) {
        return "'" + texto.replace("'", "'\\''") + "'";
    }

    private static String entreDuplas(String texto) {
        return "\"" + texto.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static Texto valor(Random acaso, Optional<String> repete) {
        String aspas = um(acaso, List.of("", "", "'", "\""));
        return new Texto(aspas + repete.orElse(aspas.isEmpty() ? semAspas(acaso) : entreAspas(acaso, aspas)) + aspas, aspas +
            "[OCULTO]" + aspas);
    }

    /**
     * Um valor que o terminal ou uma frase leriam inteiro. Separador só no meio de letras; nas pontas, letra ou número, porque
     * a pontuação do fim é da frase.
     */
    private static String semAspas(Random acaso) {
        String comeco = um(acaso, List.of("", "", "", "{", "[", "{!@#", "$", "!", "/", "%", "+", "{a}&", "(a);", "[a].",
                "{a}:", "{a}", "(a),", "[a]]"));
        StringBuilder valor = new StringBuilder(comeco).append(letras(acaso));
        for (int i = acaso.nextInt(4); i > 0; i--) {
            valor.append(um(acaso, List.of(
                            ";", "&", "|", ",", "!", "@", "#", "$", "%", "^", "*", "+", "-", "_", "/", "?", ".", "~", "(", "}", "&x=",
                            ";y=",
                            "\\$", "\\ ",
                            "\"b c\"", "\"b \\\" c\"", "'b c'", "\"b\"'c d'", "\"\\\\\"")))
                    .append(letras(acaso));
        }
        return valor.toString();
    }

    /** Entre aspas cabe tudo, até as próprias aspas, se tiverem uma barra a mais. Barras aos pares são letras. */
    private static String entreAspas(Random acaso, String aspas) {
        StringBuilder valor = new StringBuilder(letras(acaso));
        for (int i = acaso.nextInt(6); i > 0; i--) {
            valor.append(um(acaso, List.of(
                            aspas.equals("'") ? "'\\''" : "'", " ", ";", " && ", "; ", "|", ",", "]", "[", "{", "}", "=", ": ", "\n",
            "\\" + aspas, "#",
                            "/", "\\\\", "&x=",
                            ";y=", " curl ", "; docker ")))
                    .append(letras(acaso));
        }
        return valor.append(um(acaso, List.of("", "", "", "\\\\", "!", "="))).toString();
    }

    private static String deEndereco(Random acaso) {
        StringBuilder senha = new StringBuilder(um(acaso, List.of("", "", "/", "?", "#", "8080/", "443/@", "80?", "@", ":", "%2F")));
        for (int i = 1 + acaso.nextInt(4); i > 0; i--) {
            senha.append(letras(acaso)).append(um(acaso, List.of("", "/", "?", "@", ":", "!", ";", "&", "=", ",", "$", "'k", "%40")));
        }
        return senha.toString();
    }

    private static String lista(Random acaso) {
        if (acaso.nextInt(4) == 0) {
            return um(acaso, List.of("(\"@ )@\" \"@\")", "('@', @)", "{\"@ }\", \"@\"}", "(@ @)")).replace("@", letras(acaso));
        }
        StringBuilder lista = new StringBuilder("[");
        for (int i = 1 + acaso.nextInt(acaso.nextInt(50) == 0 ? 500 : 4); i > 0; i--) {
            String aspas = um(acaso, List.of("\"", "'"));
            lista.append(um(acaso, List.of("null", "true", "123", "-1.5", letras(acaso), "[]", "[1, \"a]\"]", "{\"a\": \"]\"}",
                            aspas + entreAspas(acaso, aspas) + aspas)))
                    .append(i > 1 ? um(acaso, List.of(",", ", ", ",\n  ")) : "");
        }
        return lista.append(um(acaso, List.of("]", "\n]", " ]"))).toString();
    }

    private static String listaCom(Random acaso, String item) {
        return um(acaso, List.of("(\"#\" \"@\")", "('@' #)", "(# @)", "(\"\" '@')", "{\"#\", \"@\"}", "{@, #}", "[\"#\", \"@\"]", "['@']",
                "[\n  \"#\",\n  \"@\"\n]")).replace("@", item).replace("#", letras(acaso));
    }

    /** Em YAML, a linha toda é do valor, com o que houver nela. */
    private static String linha(Random acaso) {
        StringBuilder linha = new StringBuilder(letras(acaso));
        for (int i = acaso.nextInt(4); i > 0; i--) {
            linha.append(um(acaso, List.of(" ", ": ", " # ", "=", ", ", "; ", " && ", "[", "{", "&x=", "'", "@"))).append(letras(acaso));
        }
        return linha.toString();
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
