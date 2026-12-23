package com.exemplo.app.controller.dto;

import com.exemplo.app.service.diario.Detalhes;
import java.time.LocalDate;
import java.util.List;

/** A página de detalhes. Caminho, frase, quantidade, alvo e detalhe são nulos quando não há o que mostrar. */
public record DetalhesResposta(LocalDate data, String dia, String projeto, String caminho, String frase, String quantidade,
        List<Item> itens) {

    public record Item(String alvo, List<Acao> acoes) {
    }

    public record Acao(String hora, String tipo, String detalhe, String resultado) {
    }

    public static DetalhesResposta de(Detalhes detalhes) {
        return new DetalhesResposta(detalhes.data(), Textos.dia(detalhes.data()), detalhes.projeto().nome(),
                detalhes.projeto().caminho(), detalhes.frase(), detalhes.quantidade(),
                detalhes.itens().stream().map(item -> new Item(item.alvo(), item.acoes().stream()
                        .map(acao -> new Acao(Textos.hora(acao.hora()), Textos.tipo(acao.tipo()), acao.detalhe(),
                                Textos.resultado(acao.resultado()))).toList())).toList());
    }
}
