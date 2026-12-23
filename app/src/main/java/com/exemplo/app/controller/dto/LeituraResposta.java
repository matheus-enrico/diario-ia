package com.exemplo.app.controller.dto;

import com.exemplo.app.service.leitura.Situacao;

/** O que a página conta sobre a leitura. Sem frase quando não há nada a contar. */
public record LeituraResposta(String frase, boolean terminou) {

    private static final String DE_NOVO = ". O programa procura de novo a cada 30 segundos.";

    public static LeituraResposta de(Situacao situacao) {
        return switch (situacao) {
            case Situacao.Procurando _ -> new LeituraResposta("Procurando registros.", false);
            case Situacao.Lendo(int lidos, int total) ->
                    new LeituraResposta("Lendo registros: " + lidos + " de " + total + " arquivos", false);
            case Situacao.SemRegistros sem -> new LeituraResposta(problema(sem) + sem.pasta() + DE_NOVO, true);
            case Situacao.EmDia _ -> new LeituraResposta(null, true);
        };
    }

    private static String problema(Situacao.SemRegistros sem) {
        return switch (sem.problema()) {
            case NAO_EXISTE -> "A pasta de registros não existe: ";
            case VAZIA -> "A pasta de registros está vazia, sem nenhum arquivo .jsonl: ";
            case SEM_PERMISSAO -> "O programa não tem permissão para ler a pasta de registros: ";
        };
    }
}
