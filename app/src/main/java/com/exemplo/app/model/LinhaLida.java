package com.exemplo.app.model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * O que uma linha de registro, com o número dela no arquivo, conta: de que sessão é, em que pasta estava, que ações traz,
 * como terminaram outras e o que a pessoa ou a IA disse.
 */
public record LinhaLida(long numero, Identificador sessao, Instant instante, boolean deSubagente,
        Optional<TextoCru> pasta, List<Uso> usos, List<Retorno> retornos,
        Optional<Fala> fala) {
}
