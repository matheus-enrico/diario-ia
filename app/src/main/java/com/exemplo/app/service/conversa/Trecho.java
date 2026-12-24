package com.exemplo.app.service.conversa;

import com.exemplo.app.repository.MensagemRepository.Marcas;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** O pedaço de uma mensagem em volta das palavras achadas. */
final class Trecho {

    /** O índice corta por palavra, e uma "palavra" pode ter milhares de letras. */
    private static final int MAIS_LETRAS = 150;
    private static final String CORTE = "…";

    private Trecho() {
    }

    /** Sorteadas a cada busca: nenhum texto guardado consegue imitá-las. */
    static Marcas marcas() {
        return new Marcas(UUID.randomUUID().toString(), UUID.randomUUID().toString());
    }

    static List<Busca.Pedaco> pedacos(String trecho, Marcas marcas) {
        List<Busca.Pedaco> pedacos = new ArrayList<>();
        int lido = 0;
        int abre = trecho.indexOf(marcas.abre());
        while (abre >= 0) {
            int fecha = trecho.indexOf(marcas.fecha(), abre);
            junta(pedacos, pedacos.isEmpty() ? fim(trecho.substring(lido, abre)) : meio(trecho.substring(lido, abre)), false);
            junta(pedacos, comeco(trecho.substring(abre + marcas.abre().length(), fecha)), true);
            lido = fecha + marcas.fecha().length();
            abre = trecho.indexOf(marcas.abre(), lido);
        }
        junta(pedacos, comeco(trecho.substring(lido)), false);
        return pedacos;
    }

    private static void junta(List<Busca.Pedaco> pedacos, String texto, boolean destaque) {
        if (!texto.isEmpty()) {
            pedacos.add(new Busca.Pedaco(texto, destaque));
        }
    }

    private static String comeco(String texto) {
        return texto.length() <= MAIS_LETRAS ? texto : texto.substring(0, semPartirEmoji(texto, MAIS_LETRAS)) + CORTE;
    }

    private static String fim(String texto) {
        return texto.length() <= MAIS_LETRAS ? texto
                : CORTE + texto.substring(semPartirEmoji(texto, texto.length() - MAIS_LETRAS));
    }

    private static String meio(String texto) {
        return texto.length() <= 2 * MAIS_LETRAS ? texto
                : comeco(texto) + texto.substring(semPartirEmoji(texto, texto.length() - MAIS_LETRAS));
    }

    private static int semPartirEmoji(String texto, int corte) {
        return Character.isLowSurrogate(texto.charAt(corte)) ? corte - 1 : corte;
    }
}
