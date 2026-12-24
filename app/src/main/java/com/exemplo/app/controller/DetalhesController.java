package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.DetalhesResposta;
import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.Linha;
import com.exemplo.app.service.diario.Detalhes;
import com.exemplo.app.service.diario.DetalhesService;
import java.time.LocalDate;
import java.util.Optional;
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

    /** De uma linha do resumo ou, com {@code aviso} no endereço, de um aviso. */
    @GetMapping("/detalhes")
    String detalhes(@RequestParam(required = false) String dia, @RequestParam(required = false) String projeto,
            @RequestParam(required = false) String linha, @RequestParam(required = false) String aviso,
            @RequestParam(required = false) String pagina, Model modelo) {
        LocalDate data = Endereco.data(dia);
        long codigo = Endereco.projeto(projeto);
        Aviso avisado = aviso == null ? null : Endereco.aviso(aviso);
        Linha escolhida = aviso == null ? Endereco.linha(linha) : null;
        int numero = Endereco.pagina(pagina);
        if (!detalhes.existe(codigo)) {
            throw Endereco.projetoNaoEncontrado();
        }
        Optional<Detalhes> achados = aviso == null ? detalhes.detalhes(data, codigo, escolhida, numero)
                : detalhes.detalhes(data, codigo, avisado, numero);
        modelo.addAttribute("detalhes", achados.map(daPagina -> DetalhesResposta.de(daPagina, codigo,
                aviso == null ? "linha=" + linha : "aviso=" + aviso)).orElseThrow(Endereco::paginaNaoEncontrada));
        return "detalhes";
    }
}
