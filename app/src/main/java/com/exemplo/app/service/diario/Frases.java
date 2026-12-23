package com.exemplo.app.service.diario;

import com.exemplo.app.model.Contagem;
import java.util.List;

/** As frases do resumo, com o singular e o plural certos. */
final class Frases {

    private static final int MAIS_SITES = 3;

    private Frases() {
    }

    /** @param sites os nomes dos sites, usados só na linha deles */
    static String resumo(Contagem contagem, List<String> sites) {
        return switch (contagem.linha()) {
            case ARQUIVOS -> arquivos(contagem.criados(), contagem.unidades() - contagem.criados());
            case SITES -> sites(sites);
            case OUTROS -> "Rodou " + conta(contagem.unidades(), "outro comando", "outros comandos");
        };
    }

    static String quantidade(Contagem contagem) {
        return switch (contagem.linha()) {
            case ARQUIVOS -> conta(contagem.unidades(), "arquivo", "arquivos");
            case SITES -> conta(contagem.unidades(), "site", "sites");
            case OUTROS -> conta(contagem.unidades(), "ação", "ações");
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

    private static String conta(int quantos, String um, String varios) {
        return quantos + " " + (quantos == 1 ? um : varios);
    }
}
