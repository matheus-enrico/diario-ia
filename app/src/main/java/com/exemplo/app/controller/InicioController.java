package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.ProjetoResposta;
import com.exemplo.app.service.diario.DiarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class InicioController {

    private final DiarioService diario;

    InicioController(DiarioService diario) {
        this.diario = diario;
    }

    @GetMapping("/")
    String inicio(Model pagina) {
        pagina.addAttribute("projetos", diario.projetos().stream().map(ProjetoResposta::de).toList());
        return "inicio";
    }
}
