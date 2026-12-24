package com.exemplo.app.controller.dto;

import com.exemplo.app.model.Autor;
import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Tipo;
import java.text.BreakIterator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Como datas, tipos e resultados são escritos nas páginas e no MCP. */
public final class Textos {

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' uuuu", BRASIL);
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu, HH:mm", BRASIL);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", BRASIL);

    private static final int MAIS_LETRAS = 300;

    private Textos() {
    }

    static String dia(LocalDate data) {
        return DIA.format(data);
    }

    static String hora(LocalTime hora) {
        return HORA.format(hora);
    }

    public static String quando(LocalDateTime momento) {
        return QUANDO.format(momento);
    }

    public static String autor(Autor autor) {
        return switch (autor) {
            case PESSOA -> "Pessoa";
            case IA -> "IA";
        };
    }

    static String tipo(Tipo tipo) {
        return switch (tipo) {
            case ESCREVEU -> "alterou";
            case TESTOU -> "rodou testes";
            case ACESSOU_SITE -> "acessou site";
            case OUTRO -> "outro comando";
            default -> tipo.name().toLowerCase(Locale.ROOT);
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

    /** As primeiras 300 letras de um texto maior do que isso, sem partir um emoji. Nulo se ele cabe inteiro. */
    static String comeco(String texto) {
        if (texto == null || texto.length() <= MAIS_LETRAS) {
            return null;
        }
        BreakIterator letras = BreakIterator.getCharacterInstance(BRASIL);
        // Só um pedaço: o texto inteiro pode ter milhões de letras.
        letras.setText(texto.substring(0, Math.min(texto.length(), 2 * MAIS_LETRAS)));
        int corte = letras.isBoundary(MAIS_LETRAS) ? MAIS_LETRAS : letras.preceding(MAIS_LETRAS);
        // Uma "letra" feita de centenas de acentos não caberia nem sozinha.
        return texto.substring(0, corte > 0 ? corte : MAIS_LETRAS) + "…";
    }
}
