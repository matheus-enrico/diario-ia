package com.exemplo.app.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
class RecusaDePedidos {

    @ExceptionHandler
    ModelAndView recusa(PedidoRecusado recusado) {
        ModelAndView pagina = new ModelAndView("erro", "erro", recusado.pagina());
        pagina.setStatus(recusado.situacao());
        return pagina;
    }
}
