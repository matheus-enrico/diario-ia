package com.exemplo.app.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.Controller;

/** Só dos testes: quebra com qualquer método, até um inventado. */
@Component("/teste/quebra-sempre")
public class RotaQueQuebra implements Controller {

    @Override
    public ModelAndView handleRequest(HttpServletRequest pedido, HttpServletResponse resposta) {
        throw new IllegalStateException("detalhe técnico");
    }
}
