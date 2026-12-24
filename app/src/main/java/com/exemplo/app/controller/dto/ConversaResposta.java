package com.exemplo.app.controller.dto;

import com.exemplo.app.service.conversa.Conversa;
import java.time.LocalDateTime;
import java.util.List;

/** A página de uma conversa. O endereço para ver mais vem nulo no começo e no fim dela. */
public record ConversaResposta(String projeto, String caminho, List<Mensagem> mensagens, String maisAntes, String maisDepois,
        String volta) {

    /** @param ancora o nome do lugar dela na página, para o endereço levar direto a ela */
    public record Mensagem(String ancora, String autor, LocalDateTime momento, String quando, String texto,
            boolean escolhida) {
    }

    public static ConversaResposta de(Conversa conversa, ConversaPedido pedido, BuscaPedido busca) {
        List<Conversa.Item> itens = conversa.mensagens();
        return new ConversaResposta(conversa.projeto().nome(), conversa.projeto().caminho(),
                itens.stream().map(ConversaResposta::mensagem).toList(),
                // Quem pede mais continua a ler de onde parou: a página abre na mensagem que estava na ponta.
                conversa.maisAntes() ? busca.conversa(pedido.comMaisAntes(), itens.getFirst().mensagem()) : null,
                conversa.maisDepois() ? busca.conversa(pedido.comMaisDepois(), itens.getLast().mensagem()) : null,
                busca.volta());
    }

    static String ancora(String mensagem) {
        return "m-" + mensagem;
    }

    private static Mensagem mensagem(Conversa.Item item) {
        return new Mensagem(ancora(item.mensagem()), Textos.autor(item.autor()), item.quando(), Textos.quando(item.quando()),
                item.texto(), item.escolhida());
    }
}
