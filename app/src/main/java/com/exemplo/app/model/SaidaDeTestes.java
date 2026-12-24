package com.exemplo.app.model;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê, na saída de um comando, o resumo que a ferramenta de testes escreveu. Só vale a linha inteira na forma exata de cada
 * ferramenta: um nome de teste ou uma frase com "0 failures" não diz nada. Uma falha em qualquer resumo vence.
 */
public final class SaidaDeTestes {

    private static final int MAIOR_LINHA = 300;
    private static final Pattern CORES = Pattern.compile("\u001b\\[[0-9;]{0,20}m");

    /** Com o tempo no fim, a linha é de uma classe só: serve para dizer que falhou, e não que tudo passou. */
    private static final Pattern MAVEN = Pattern.compile("(?:\\[(?:INFO|WARNING|ERROR)] +)?Tests run: (?<total>\\d+), "
            + "Failures: (?<falhas>\\d+), Errors: (?<erros>\\d+), Skipped: \\d+(?:, Flakes: \\d+)?(?<classe>, Time elapsed: .+)?");
    private static final Pattern GRADLE = Pattern.compile("BUILD SUCCESSFUL in (?:\\d+(?:ms|[hms]) ?)+");
    private static final Pattern GRADLE_FALHOU = Pattern.compile("BUILD FAILED in (?:\\d+(?:ms|[hms]) ?)+|\\d+ tests? completed, [1-9]\\d* failed.*");
    private static final Pattern JEST = Pattern.compile("(?:Tests|Test Suites): +(?<partes>(?:\\d+ [a-z]+, )+)\\d+ total");
    private static final Pattern VITEST = Pattern.compile("(?:Tests|Test Files) +(?<partes>\\d+ [a-z]+(?: \\| \\d+ [a-z]+)*) \\(\\d+\\)");
    private static final Pattern PYTEST = Pattern.compile("(?:=+ )?(?<partes>\\d+ [a-z]+(?:, \\d+ [a-z]+(?: passed)?)*) in \\d+\\.\\d+s"
            + "(?: \\(\\d+:\\d\\d:\\d\\d\\))?(?: =+)?");
    private static final Pattern GO = Pattern.compile("ok {2}\t\\S+\t(?:\\d+\\.\\d+s|\\(cached\\))(?:\tcoverage: .*)?");
    private static final Pattern GO_FALHOU = Pattern.compile("FAIL(?:\t\\S.*)?|--- FAIL: \\S+ \\(\\d+\\.\\d+s\\)");

    private static final List<Pattern> COM_PARTES = List.of(JEST, VITEST, PYTEST);
    private static final Pattern PASSOU = Pattern.compile("\\b[1-9]\\d* passed\\b");
    private static final Pattern FALHOU = Pattern.compile("\\b[1-9]\\d* (?:failed|errors?)\\b");

    private SaidaDeTestes() {
    }

    /** Sucesso ou falha. Vazio se a saída não traz resumo de nenhuma ferramenta conhecida. */
    public static Optional<Resultado> resultado(String saida) {
        List<Resultado> resumos = saida.lines().filter(linha -> linha.length() <= MAIOR_LINHA)
                .map(linha -> CORES.matcher(linha).replaceAll("").strip()).flatMap(linha -> daLinha(linha).stream()).distinct().toList();
        return resumos.contains(Resultado.FALHA) ? Optional.of(Resultado.FALHA) : resumos.stream().findFirst();
    }

    private static Optional<Resultado> daLinha(String linha) {
        Matcher maven = MAVEN.matcher(linha);
        if (maven.matches()) {
            boolean falhou = !zero(maven.group("falhas")) || !zero(maven.group("erros"));
            boolean passou = !zero(maven.group("total")) && maven.group("classe") == null;
            return resultado(falhou, passou);
        }
        for (Pattern forma : COM_PARTES) {
            Matcher resumo = forma.matcher(linha);
            if (resumo.matches()) {
                String partes = resumo.group("partes");
                return resultado(FALHOU.matcher(partes).find(), PASSOU.matcher(partes).find());
            }
        }
        return resultado(GRADLE_FALHOU.matcher(linha).matches() || GO_FALHOU.matcher(linha).matches(),
                GRADLE.matcher(linha).matches() || GO.matcher(linha).matches());
    }

    private static boolean zero(String numero) {
        return numero.chars().allMatch(algarismo -> algarismo == '0');
    }

    private static Optional<Resultado> resultado(boolean falhou, boolean passou) {
        return falhou ? Optional.of(Resultado.FALHA) : passou ? Optional.of(Resultado.SUCESSO) : Optional.empty();
    }
}
