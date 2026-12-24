package com.exemplo.app.controller.mcp;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.controller.Endereco;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** O que veio numa chamada, já conferido: só os parâmetros da ferramenta, e todos em texto. */
final class Argumentos {

    private final Map<String, Object> valores;

    private Argumentos(Map<String, Object> valores) {
        this.valores = valores;
    }

    static Argumentos de(Map<String, Object> recebidos, List<Ferramenta.Parametro> parametros) {
        Map<String, Object> valores = recebidos == null ? Map.of() : recebidos;
        List<String> nomes = parametros.stream().map(Ferramenta.Parametro::nome).toList();
        // Um filtro com o nome errado, se fosse ignorado, daria uma resposta que parece certa.
        if (!nomes.containsAll(valores.keySet())) {
            throw new PedidoErrado("Há um parâmetro que esta ferramenta não tem. Ela só recebe: " + String.join(", ", nomes) + ".");
        }
        String tortos = nomes.stream().filter(nome -> valores.get(nome) != null && !(valores.get(nome) instanceof String))
                .collect(joining(", "));
        if (!tortos.isEmpty()) {
            throw new PedidoErrado("Escreva como texto, entre aspas: " + tortos + ".");
        }
        return new Argumentos(valores);
    }

    /** Vazio se não veio. */
    String texto(String nome) {
        return valores.get(nome) instanceof String texto ? texto : "";
    }

    /** Nula se não veio: sem data é não filtrar; mal escrita é que é erro. */
    LocalDate data(String nome, String fraseDeErro) {
        String texto = texto(nome);
        return texto.isEmpty() ? null : Endereco.dataEscrita(texto).orElseThrow(() -> new PedidoErrado(fraseDeErro));
    }
}
