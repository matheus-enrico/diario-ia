package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.ErroResposta;
import org.springframework.http.HttpStatus;

/** O endereço pede algo que não existe ou está mal escrito. Traz a página que explica, sem repetir o que foi pedido. */
class PedidoRecusado extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final HttpStatus situacao;
    private final transient ErroResposta pagina;

    PedidoRecusado(HttpStatus situacao, ErroResposta pagina) {
        super(pagina.titulo());
        this.situacao = situacao;
        this.pagina = pagina;
    }

    HttpStatus situacao() {
        return situacao;
    }

    ErroResposta pagina() {
        return pagina;
    }
}
