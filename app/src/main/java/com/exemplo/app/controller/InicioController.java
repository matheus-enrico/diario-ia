package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.LeituraResposta;
import com.exemplo.app.controller.dto.ProjetoResposta;
import com.exemplo.app.service.diario.DiarioService;
import com.exemplo.app.service.leitura.Rodada;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class InicioController {

    private final DiarioService diario;
    private final Rodada rodada;

    InicioController(DiarioService diario, Rodada rodada) {
        this.diario = diario;
        this.rodada = rodada;
    }

    @GetMapping("/")
    String inicio(Model pagina) {
        pagina.addAttribute("leitura", LeituraResposta.de(rodada.situacao()));
        pagina.addAttribute("projetos", diario.projetos().stream().map(ProjetoResposta::de).toList());
        return "inicio";
    }
}
