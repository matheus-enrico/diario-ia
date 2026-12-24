package com.exemplo.app.service.conversa;

import static java.util.stream.Collectors.joining;

import java.text.Normalizer;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** Transforma o que a pessoa digitou na consulta do índice. */
final class Consulta {

    /** Um sinal solto, como um acento sozinho, não é palavra; depois de uma letra, faz parte dela. */
    private static final Pattern PALAVRA = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*+");

    /**
     * O que pode ser o começo de outra palavra. Com uma ou duas letras, acharia quase tudo, e devagar. Um número no fim vale
     * inteiro: quem busca 401 não quer 4012.
     */
    private static final Pattern COMECO = Pattern.compile(".{2,}[^\\p{N}]");

    private Consulta() {
    }

    /**
     * Cada palavra entre aspas, que o índice lê como texto e nunca como AND, NEAR ou coluna. Juntas, todas têm de aparecer.
     * O asterisco fora das aspas acha também as que só começam assim.
     * Vazia se não há nenhuma palavra.
     */
    static String de(String texto) {
        return PALAVRA.matcher(Normalizer.normalize(texto, Normalizer.Form.NFC)).results().map(MatchResult::group).distinct()
                .map(palavra -> '"' + palavra + (COMECO.matcher(palavra).matches() ? "\"*" : "\"")).collect(joining(" "));
    }
}
