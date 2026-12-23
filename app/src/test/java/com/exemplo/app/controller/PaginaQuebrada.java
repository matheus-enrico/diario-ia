package com.exemplo.app.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Só dos testes: uma página que escreve bastante e quebra no fim, com um erro que traz o texto recebido. */
@Controller
public class PaginaQuebrada {

    @GetMapping("/teste/quebrada")
    String quebrada(@RequestParam(defaultValue = "") String texto, Model pagina) {
        pagina.addAttribute("item", new Item(texto));
        return "quebrada";
    }

    @GetMapping("/teste/numero")
    String numero(@RequestParam int numero) {
        return "inicio";
    }

    public record Item(String texto) {

        public String estoura() {
            throw new IllegalStateException("detalhe técnico " + texto);
        }
    }
}
