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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Traduz uma linha do registro. Só aqui se conhecem os nomes de campo do Claude Code. */
class Tradutor {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Vazio quando a linha é de um tipo que não interessa ao diário. */
    Optional<LinhaLida> traduz(byte[] linha) throws LinhaInvalida {
        JsonNode raiz = json(linha);
        String tipo = raiz.path("type").asString("");
        boolean daIa = "assistant".equals(tipo);
        if (!daIa && !"user".equals(tipo)) {
            return Optional.empty();
        }
        return Optional.of(new LinhaLida(
                identificador(raiz.path("sessionId")),
                instante(raiz.path("timestamp")),
                raiz.path("isSidechain").asBoolean(false),
                pasta(raiz.path("cwd")),
                daIa ? usos(raiz.path("message").path("content")) : List.of()));
    }

    private static JsonNode json(byte[] linha) throws LinhaInvalida {
        try {
            JsonNode raiz = JSON.readTree(linha);
            if (!raiz.isObject()) {
                throw new LinhaInvalida();
            }
            return raiz;
        } catch (JacksonException e) {
            throw new LinhaInvalida(e);
        }
    }

    private static List<Uso> usos(JsonNode blocos) throws LinhaInvalida {
        List<Uso> usos = new ArrayList<>();
        for (JsonNode bloco : blocos) {
            if ("tool_use".equals(bloco.path("type").asString(""))) {
                usos.add(new Uso(identificador(bloco.path("id"))));
            }
        }
        return usos;
    }

    private static Identificador identificador(JsonNode campo) throws LinhaInvalida {
        if (!campo.isString() || !Identificador.aceita(campo.stringValue())) {
            throw new LinhaInvalida();
        }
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
