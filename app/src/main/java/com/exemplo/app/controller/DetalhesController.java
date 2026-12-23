package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.DetalhesResposta;
import com.exemplo.app.model.Linha;
import com.exemplo.app.service.diario.DetalhesService;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class DetalhesController {

    private final DetalhesService detalhes;

    DetalhesController(DetalhesService detalhes) {
        this.detalhes = detalhes;
    }

    @GetMapping("/detalhes")
    String detalhes(@RequestParam(required = false) String dia, @RequestParam(required = false) String projeto,
            @RequestParam(required = false) String linha, @RequestParam(required = false) String pagina, Model modelo) {
        LocalDate data = Endereco.data(dia);
        long codigo = Endereco.projeto(projeto);
        Linha escolhida = Endereco.linha(linha);
        int numero = Endereco.pagina(pagina);
        if (!detalhes.existe(codigo)) {
            throw Endereco.projetoNaoEncontrado();
        }
        modelo.addAttribute("detalhes", detalhes.detalhes(data, codigo, escolhida, numero)
                .map(achados -> DetalhesResposta.de(achados, codigo, linha)).orElseThrow(Endereco::paginaNaoEncontrada));
        return "detalhes";
    }
}
