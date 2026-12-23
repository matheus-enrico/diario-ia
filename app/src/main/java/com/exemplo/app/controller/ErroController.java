package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.ErroResposta;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

/** A página de qualquer erro. Só frases fixas: o motivo técnico fica no log. */
@Controller
class ErroController implements ErrorController {

    @RequestMapping("/error")
    String erro(HttpServletRequest pedido, HttpServletResponse resposta, Model pagina) {
        Object codigo = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        // Sem código, alguém abriu /error direto: para quem usa, é só mais um endereço que não existe.
        int situacao = codigo instanceof Integer numero ? numero : HttpStatus.NOT_FOUND.value();
        resposta.setStatus(situacao);
        pagina.addAttribute("erro", ErroResposta.de(situacao));
        return "erro";
    }
}
