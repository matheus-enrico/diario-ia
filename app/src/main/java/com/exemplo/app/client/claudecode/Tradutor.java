package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Identificador;
import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.Uso;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Traduz uma linha do registro. Só aqui se conhecem os nomes de campo do Claude Code. */
class Tradutor {

    // O limite de tamanho é o da linha: o do Jackson, menor, recusaria um texto grande que o diário aceita.
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxStringLength(SeparadorDeLinhas.MAIOR_LINHA).build())
            .build()).build();

    /** Vazio quando a linha é de um tipo que não interessa ao diário. */
    Optional<LinhaLida> traduz(long numero, byte[] linha) throws LinhaInvalida {
        JsonNode raiz = json(linha);
        exige(raiz.path("type").isString());
        String tipo = raiz.path("type").stringValue();
        boolean daIa = "assistant".equals(tipo);
        if (!daIa && !"user".equals(tipo)) {
            return Optional.empty();
        }
        JsonNode conteudo = raiz.path("message").path("content");
        exige(conteudo.isString() || conteudo.isArray());
        return Optional.of(new LinhaLida(
                numero,
                identificador(raiz.path("sessionId")),
                instante(raiz.path("timestamp")),
                raiz.path("isSidechain").asBoolean(false),
                pasta(raiz.path("cwd")),
                daIa ? usos(conteudo) : List.of()));
    }

    private static JsonNode json(byte[] linha) throws LinhaInvalida {
        try {
            JsonNode raiz = JSON.readTree(linha);
            exige(raiz.isObject());
            return raiz;
        } catch (JacksonException e) {
            throw new LinhaInvalida(e);
        }
    }

    private static void exige(boolean esperado) throws LinhaInvalida {
        if (!esperado) {
            throw new LinhaInvalida();
        }
    }

    private static List<Uso> usos(JsonNode blocos) throws LinhaInvalida {
        List<Uso> usos = new ArrayList<>();
        for (JsonNode bloco : blocos) {
            if ("tool_use".equals(bloco.path("type").asString(""))) {
                usos.add(new Uso(identificador(bloco.path("id")), detalhe(bloco)));
            }
        }
        return usos;
    }

    private static TextoCru detalhe(JsonNode bloco) {
        String ferramenta = bloco.path("name").asString("");
        JsonNode entrada = bloco.path("input");
        JsonNode detalhe = switch (ferramenta) {
            case "Bash" -> entrada.path("command");
            case "Write", "Edit", "MultiEdit", "Read" -> entrada.path("file_path");
            case "NotebookEdit" -> entrada.path("notebook_path");
            default -> entrada.path("");
        };
        return new TextoCru(detalhe.isString() ? detalhe.stringValue() : ferramenta);
    }

    private static Identificador identificador(JsonNode campo) throws LinhaInvalida {
        exige(campo.isString() && Identificador.aceita(campo.stringValue()));
        return new Identificador(campo.stringValue());
    }

    private static Instant instante(JsonNode campo) throws LinhaInvalida {
        try {
            // Em milissegundos, como no banco: hora fora do que ele guarda é recusada já aqui.
            return Instant.ofEpochMilli(Instant.parse(campo.asString("")).toEpochMilli());
        } catch (DateTimeException | ArithmeticException e) {
            throw new LinhaInvalida(e);
        }
    }

    private static Optional<TextoCru> pasta(JsonNode campo) {
        return campo.isString() && !campo.stringValue().isBlank()
                ? Optional.of(new TextoCru(campo.stringValue()))
                : Optional.empty();
    }
}
