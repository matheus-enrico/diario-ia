package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.ErroResposta;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.Controller;

/**
 * A página de qualquer erro. Só frases fixas: o motivo técnico fica no log. O nome do componente é o endereço dela, porque
 * o erro chega com o método do pedido que falhou, até um inventado, e uma rota comum teria de dizer quais aceita.
 */
@Component("/error")
class ErroController implements Controller, ErrorController {

    @Override
    public ModelAndView handleRequest(HttpServletRequest pedido, HttpServletResponse resposta) {
        Object codigo = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        // Sem código, alguém abriu /error direto: para quem usa, é só mais um endereço que não existe.
        int situacao = codigo instanceof Integer numero ? numero : HttpStatus.NOT_FOUND.value();
        resposta.setStatus(situacao);
        return new ModelAndView("erro", "erro", ErroResposta.de(situacao));
    }
}
