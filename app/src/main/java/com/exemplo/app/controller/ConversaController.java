package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.BuscaPedido;
import com.exemplo.app.controller.dto.ConversaPedido;
import com.exemplo.app.controller.dto.ConversaResposta;
import com.exemplo.app.service.conversa.ConversaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class ConversaController {

    private final ConversaService conversas;

    ConversaController(ConversaService conversas) {
        this.conversas = conversas;
    }

    /** Os campos da busca vêm junto só para dar para voltar a ela. */
    @GetMapping("/conversa")
    String conversa(@RequestParam(defaultValue = "") String sessao, @RequestParam(defaultValue = "") String mensagem,
            @RequestParam(required = false) String antes, @RequestParam(required = false) String depois, BuscaPedido busca,
            Model modelo) {
        ConversaPedido pedido = new ConversaPedido(sessao, mensagem, quantas(antes), quantas(depois));
        modelo.addAttribute("conversa", conversas.emVolta(sessao, mensagem, pedido.antes(), pedido.depois())
                .map(achada -> ConversaResposta.de(achada, pedido, busca)).orElseThrow(Endereco::conversaNaoEncontrada));
        return "conversa";
    }

    private static int quantas(String texto) {
        return texto == null ? ConversaPedido.DE_CADA_VEZ : Endereco.quantidade(texto);
    }
}
