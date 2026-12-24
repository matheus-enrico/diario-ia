package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.MesResposta;
import com.exemplo.app.service.diario.DiarioService;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** Põe em cada página o mês do dia que ela mostra ou, se ela não é de um dia, o mês de hoje. */
@ControllerAdvice(assignableTypes = {InicioController.class, DetalhesController.class, BuscaController.class, ConversaController.class})
class CalendarioNaLateral {

    private final DiarioService diario;

    CalendarioNaLateral(DiarioService diario) {
        this.diario = diario;
    }

    /** Uma data mal escrita não é tratada aqui: a página dela a recusa logo em seguida. */
    @ModelAttribute("mes")
    MesResposta mes(@RequestParam(required = false) String dia) {
        LocalDate daPagina = Endereco.dataEscrita(dia).orElse(null);
        return MesResposta.de(diario.mes(YearMonth.from(daPagina == null ? diario.hoje() : daPagina)), daPagina);
    }
}
