package com.exemplo.app.service.leitura;

import com.exemplo.app.model.ProblemaDaPasta;
import java.nio.file.Path;

/** Em que pé está a leitura dos registros. */
public sealed interface Situacao {

    /** O programa acabou de ligar e ainda não sabe quantos registros há. */
    record Procurando() implements Situacao {
    }

    /** Só na primeira leitura: as seguintes trazem pouca coisa e terminam logo. */
    record Lendo(int lidos, int total) implements Situacao {
    }

    record SemRegistros(ProblemaDaPasta problema, Path pasta) implements Situacao {
    }

    record EmDia() implements Situacao {
    }
}
