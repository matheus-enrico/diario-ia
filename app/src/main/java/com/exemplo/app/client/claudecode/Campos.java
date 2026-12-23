package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Identificador;
import tools.jackson.databind.JsonNode;

/** As exigências que valem para qualquer linha do registro. */
final class Campos {

    private Campos() {
    }

    static void exige(boolean esperado) throws LinhaInvalida {
        if (!esperado) {
            throw new LinhaInvalida();
        }
    }

    static Identificador identificador(JsonNode campo) throws LinhaInvalida {
        exige(campo.isString() && Identificador.aceita(campo.stringValue()));
        return new Identificador(campo.stringValue());
    }
}
