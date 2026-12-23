package com.exemplo.app.controller.dto;

import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Tipo;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Como datas, tipos e resultados são escritos nas páginas. */
final class Textos {

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' uuuu", BRASIL);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", BRASIL);

    private Textos() {
    }

    static String dia(LocalDate data) {
        return DIA.format(data);
    }

    static String hora(LocalTime hora) {
        return HORA.format(hora);
    }

    static String tipo(Tipo tipo) {
        return switch (tipo) {
            case CRIOU -> "criou";
            case ESCREVEU, ALTEROU -> "alterou";
            case LEU -> "leu";
            case TESTOU -> "rodou testes";
            case APAGOU -> "apagou";
            case INSTALOU -> "instalou";
            case COMPILOU -> "compilou";
            case ACESSOU_SITE -> "acessou site";
            case OUTRO -> "outro comando";
        };
    }

    static String resultado(Resultado resultado) {
        return switch (resultado) {
            case SUCESSO -> "sucesso";
            case FALHA -> "falha";
            case DESCONHECIDO -> "desconhecido";
            case NAO_EXECUTADA -> "não executada";
        };
    }
}
