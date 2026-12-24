package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.DiaResposta;
import com.exemplo.app.controller.dto.LeituraResposta;
import com.exemplo.app.service.diario.DiarioService;
import com.exemplo.app.service.leitura.Rodada;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class InicioController {

    private final DiarioService diario;
    private final Rodada rodada;

    InicioController(DiarioService diario, Rodada rodada) {
        this.diario = diario;
        this.rodada = rodada;
    }

    /** Sem data no endereço, mostra hoje. */
    @GetMapping("/")
    String inicio(@RequestParam(required = false) String dia, Model pagina) {
        LocalDate data = dia == null ? diario.hoje() : Endereco.data(dia);
        LeituraResposta leitura = LeituraResposta.de(rodada.situacao());
        pagina.addAttribute("leitura", leitura);
        pagina.addAttribute("dia", DiaResposta.de(diario.dia(data), diario.hoje(), leitura.frase() != null));
        return "inicio";
    }
}
