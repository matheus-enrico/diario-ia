package com.exemplo.app.client.claudecode;

import static com.exemplo.app.client.claudecode.Campos.exige;
import static com.exemplo.app.client.claudecode.Campos.identificador;

import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.TextoCru;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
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
    private static final int ULTIMO_ANO = 9999;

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
        Optional<TextoCru> pasta = pasta(raiz.path("cwd"));
        return Optional.of(new LinhaLida(
                numero,
                identificador(raiz.path("sessionId")),
                instante(raiz.path("timestamp")),
                raiz.path("isSidechain").asBoolean(false),
                pasta,
                daIa ? TradutorDeUsos.usos(conteudo, pasta) : List.of(),
                daIa ? List.of() : TradutorDeRetornos.retornos(conteudo, raiz.path("toolUseResult")),
                daIa ? TradutorDeFalas.daIa(raiz) : TradutorDeFalas.daPessoa(raiz)));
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

    private static Instant instante(JsonNode campo) throws LinhaInvalida {
        try {
            // Em milissegundos, como no banco: hora fora do que ele guarda é recusada já aqui.
            Instant instante = Instant.ofEpochMilli(Instant.parse(campo.asString("")).toEpochMilli());
            // As páginas só conhecem dias com ano de quatro algarismos, contados no fuso do computador.
            int ano = instante.atZone(ZoneId.systemDefault()).getYear();
            exige(ano >= 1 && ano <= ULTIMO_ANO);
            return instante;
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
