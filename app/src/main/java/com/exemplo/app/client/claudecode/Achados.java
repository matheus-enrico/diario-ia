package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.ProblemaDaPasta;
import java.util.List;
import java.util.Optional;

/** Os registros que há na pasta agora. Sem nenhum, diz por quê. */
public record Achados(List<Registro> registros, Optional<ProblemaDaPasta> problema) {

    static Achados nenhum(ProblemaDaPasta problema) {
        return new Achados(List.of(), Optional.of(problema));
    }
}
