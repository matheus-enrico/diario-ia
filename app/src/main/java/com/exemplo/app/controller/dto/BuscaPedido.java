package com.exemplo.app.controller.dto;

import java.util.Map;
import org.springframework.web.util.UriComponentsBuilder;

/** O formulário da busca, como foi digitado. O que não veio no endereço chega nulo. */
public record BuscaPedido(String texto, String projeto, String de, String ate, String pagina) {

    /** Só abriu a página, sem pedir nada. */
    public boolean emBranco() {
        return texto == null && projeto == null && de == null && ate == null && pagina == null;
    }

    /** O endereço desta mesma busca, em outra página. */
    String naPagina(int numero) {
        return endereco("/busca", numero == 1 ? null : String.valueOf(numero)).toUriString();
    }

    /** O endereço desta busca, para voltar a ela. */
    String volta() {
        return endereco("/busca", pagina).toUriString();
    }

    /** O endereço de uma conversa, aberto na mensagem dada, que leva junto esta busca. */
    String conversa(ConversaPedido pedido, String abertaEm) {
        UriComponentsBuilder endereco = endereco("/conversa", pagina);
        poe(endereco, "sessao", pedido.sessao());
        poe(endereco, "mensagem", pedido.mensagem());
        if (pedido.antes() != ConversaPedido.DE_CADA_VEZ || pedido.depois() != ConversaPedido.DE_CADA_VEZ) {
            poe(endereco, "antes", String.valueOf(pedido.antes()));
            poe(endereco, "depois", String.valueOf(pedido.depois()));
        }
        return endereco.fragment(ConversaResposta.ancora(abertaEm)).toUriString();
    }

    /** Um endereço que leva junto o que foi digitado. */
    private UriComponentsBuilder endereco(String caminho, String numero) {
        UriComponentsBuilder endereco = UriComponentsBuilder.fromPath(caminho).encode();
        poe(endereco, "texto", texto);
        poe(endereco, "projeto", projeto);
        poe(endereco, "de", de);
        poe(endereco, "ate", ate);
        poe(endereco, "pagina", numero);
        return endereco;
    }

    private static void poe(UriComponentsBuilder endereco, String nome, String valor) {
        if (valor != null && !valor.isEmpty()) {
            // Como variável, tudo no valor é codificado, até "&" e "+".
            endereco.queryParam(nome, "{" + nome + "}").uriVariables(Map.of(nome, valor));
        }
    }
}
