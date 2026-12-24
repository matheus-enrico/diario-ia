package com.exemplo.app.client.claudecode;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.model.Autor;
import com.exemplo.app.model.Fala;
import com.exemplo.app.model.TextoCru;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/** O que a pessoa e a IA disseram. O que o Claude Code escreve sozinho nas mesmas linhas fica de fora. */
final class TradutorDeFalas {

    private static final String COMECO_DO_LEMBRETE = "<system-reminder>";
    private static final String FIM_DO_LEMBRETE = "</system-reminder>";
    private static final List<String> COMECOS_DO_PROGRAMA = List.of("<command-name>", "<local-command-",
            "<task-notification>", "<command-message>");

    private TradutorDeFalas() {
    }

    static Optional<Fala> daPessoa(JsonNode linha) throws LinhaInvalida {
        JsonNode origem = linha.path("origin");
        boolean daPessoa = origem.isMissingNode() || origem.isNull() || "human".equals(origem.path("kind").asString(""));
        if (!daPessoa || verdadeiro(linha, "isMeta") || verdadeiro(linha, "isSidechain")
                || verdadeiro(linha, "isCompactSummary")) {
            return Optional.empty();
        }
        String texto = semLembretes(texto(linha)).strip();
        return COMECOS_DO_PROGRAMA.stream().anyMatch(texto::startsWith) ? Optional.empty()
                : fala(linha, Autor.PESSOA, texto);
    }

    static Optional<Fala> daIa(JsonNode linha) throws LinhaInvalida {
        boolean doPrograma = "<synthetic>".equals(linha.path("message").path("model").asString(""));
        return doPrograma || verdadeiro(linha, "isSidechain") ? Optional.empty()
                : fala(linha, Autor.IA, texto(linha).strip());
    }

    private static Optional<Fala> fala(JsonNode linha, Autor autor, String texto) throws LinhaInvalida {
        return texto.isEmpty() ? Optional.empty()
                : Optional.of(new Fala(Campos.identificador(linha.path("uuid")), autor, new TextoCru(texto)));
    }

    private static boolean verdadeiro(JsonNode linha, String campo) {
        return linha.path(campo).asBoolean(false);
    }

    /** Só os blocos de texto: pensamento, saída de comando e conteúdo de arquivo vêm em blocos de outro tipo. */
    private static String texto(JsonNode linha) {
        JsonNode conteudo = linha.path("message").path("content");
        return conteudo.isString() ? conteudo.stringValue()
                : conteudo.valueStream().filter(bloco -> "text".equals(bloco.path("type").asString("")))
                        .map(bloco -> bloco.path("text").asString("")).collect(joining("\n"));
    }

    /** Lembrete que não fecha fica: pode ser a pessoa falando dele. */
    private static String semLembretes(String texto) {
        StringBuilder resto = new StringBuilder();
        int lido = 0;
        int comeco = texto.indexOf(COMECO_DO_LEMBRETE);
        while (comeco >= 0) {
            int fim = texto.indexOf(FIM_DO_LEMBRETE, comeco);
            if (fim < 0) {
                break;
            }
            resto.append(texto, lido, comeco);
            lido = fim + FIM_DO_LEMBRETE.length();
            comeco = texto.indexOf(COMECO_DO_LEMBRETE, lido);
        }
        return resto.append(texto, lido, texto.length()).toString();
    }
}
