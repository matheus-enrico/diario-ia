package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Linha;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** As frases do resumo, com o singular e o plural certos. */
final class Frases {

    private static final int MAIS_SITES = 3;

    private Frases() {
    }

    /** @param sites os nomes dos sites, usados só na linha deles */
    static String resumo(Contagem contagem, List<String> sites) {
        return switch (contagem.linha()) {
            case ARQUIVOS -> arquivos(contagem.criados(), contagem.unidades() - contagem.criados());
            case TESTES -> "Rodou os testes " + vezes(contagem) + ": " + resultado(contagem);
            case APAGOU -> "Apagou " + vezes(contagem);
            case INSTALOU -> "Instalou " + vezes(contagem);
            case COMPILOU -> "Compilou " + vezes(contagem);
            case SITES -> sites(sites);
            case OUTROS -> "Rodou " + conta(contagem.unidades(), "outro comando", "outros comandos");
        };
    }

    /** A linha como um pedaço do "E mais". */
    static String pedaco(Contagem contagem, List<String> sites) {
        String frase = contagem.linha() == Linha.SITES ? "acessou " + quantidade(contagem) : resumo(contagem, sites);
        return frase.substring(0, 1).toLowerCase(Locale.ROOT) + frase.substring(1);
    }

    static String quantidade(Contagem contagem) {
        return switch (contagem.linha()) {
            case ARQUIVOS -> conta(contagem.unidades(), "arquivo", "arquivos");
            case SITES -> conta(contagem.unidades(), "site", "sites");
            default -> conta(contagem.unidades(), "ação", "ações");
        };
    }

    private static String arquivos(int criados, int alterados) {
        if (criados == 0) {
            return "Alterou " + conta(alterados, "arquivo", "arquivos");
        }
        return "Criou " + conta(criados, "arquivo", "arquivos") + (alterados == 0 ? "" : " e alterou " + alterados);
    }

    private static String sites(List<String> sites) {
        if (sites.size() == 1) {
            return "Acessou o site " + sites.getFirst();
        }
        return "Acessou " + sites.size() + " sites: " + String.join(", ", sites.subList(0, Math.min(sites.size(), MAIS_SITES)))
                + (sites.size() > MAIS_SITES ? ", ..." : "");
    }

    /** Os de resultado desconhecido são ditos à parte: não passaram nem falharam. */
    private static String resultado(Contagem testes) {
        int desconhecidos = testes.unidades() - testes.falharam() - testes.passaram();
        if (testes.unidades() == 1) {
            return testes.falharam() == 1 ? "falhou" : testes.passaram() == 1 ? "passou" : "resultado desconhecido";
        }
        return Stream.of(parte(testes.falharam(), "falhou", "falharam"), parte(testes.passaram(), "passou", "passaram"),
                parte(desconhecidos, "com resultado desconhecido", "com resultado desconhecido"))
                .flatMap(Optional::stream).collect(joining(", "));
    }

    private static Optional<String> parte(int quantos, String um, String varios) {
        return quantos == 0 ? Optional.empty() : Optional.of(conta(quantos, um, varios));
    }

    private static String vezes(Contagem contagem) {
        return conta(contagem.unidades(), "vez", "vezes");
    }

    private static String conta(int quantos, String um, String varios) {
        return quantos + " " + (quantos == 1 ? um : varios);
    }
}
