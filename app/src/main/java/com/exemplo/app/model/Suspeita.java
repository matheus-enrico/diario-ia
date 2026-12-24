package com.exemplo.app.model;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * O que pode virar aviso, pronto para guardar. Se vira mesmo, só a consulta sabe: o projeto da sessão e o resultado da ação podem
 * chegar depois.
 *
 * @param pastas num caminho apagado, as chaves dele e de cada pasta acima: está dentro do projeto se a chave do projeto é uma delas
 * @param soSeCriou se só vale quando o resultado diz que o arquivo não existia antes
 */
public record Suspeita(Aviso aviso, Chave chave, TextoSeguro alvo, List<Chave> pastas, boolean soSeCriou) {

    static List<Suspeita> de(TextoMontado.Fontes fontes, List<Suspeito> suspeitos, boolean soSeCriou) {
        Iterator<TextoSeguro> alvos = TextoSeguro.deMontados(fontes,
                suspeitos.stream().map(Suspeito::alvo).toList()).iterator();
        return suspeitos.stream().map(suspeito -> {
            TextoCru cru = suspeito.alvo().texto();
            return new Suspeita(suspeito.aviso(), Chave.de(cru), alvos.next(),
                    suspeito.aviso() == Aviso.APAGOU_FORA ? pastas(cru.valor()) : List.of(), soSeCriou);
        }).toList();
    }

    /** De um caminho completo e sem "..". */
    private static List<Chave> pastas(String caminho) {
        List<Chave> pastas = new ArrayList<>(List.of(Chave.de(new TextoCru("/"))));
        for (int barra = caminho.indexOf('/', 1); barra > 0; barra = caminho.indexOf('/', barra + 1)) {
            pastas.add(Chave.de(new TextoCru(caminho.substring(0, barra))));
        }
        if (caminho.length() > 1) {
            pastas.add(Chave.de(new TextoCru(caminho)));
        }
        return pastas;
    }
}
