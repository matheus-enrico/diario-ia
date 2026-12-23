package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.BuscaPedido;
import com.exemplo.app.controller.dto.BuscaResposta;
import com.exemplo.app.service.conversa.Busca;
import com.exemplo.app.service.conversa.BuscaService;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
class BuscaController {

    private final BuscaService busca;

    BuscaController(BuscaService busca) {
        this.busca = busca;
    }

    @GetMapping("/busca")
    ModelAndView busca(BuscaPedido pedido) {
        Map<Long, NomeDoProjeto> projetos = busca.projetos();
        int pagina = Endereco.pagina(pedido.pagina());
        Long projeto = vazio(pedido.projeto()) ? null : Endereco.projeto(pedido.projeto());
        if (projeto != null && !projetos.containsKey(projeto)) {
            throw Endereco.projetoNaoEncontrado();
        }
        if (pedido.emBranco()) {
            return pagina(HttpStatus.OK, BuscaResposta.de(pedido, projetos, null, null));
        }
        Optional<LocalDate> inicio = Endereco.dataEscrita(pedido.de());
        Optional<LocalDate> fim = Endereco.dataEscrita(pedido.ate());
        if (inicio.isEmpty() && !vazio(pedido.de())) {
            return recusa(pedido, projetos, BuscaResposta.Erro.INICIAL_ERRADA);
        }
        if (fim.isEmpty() && !vazio(pedido.ate())) {
            return recusa(pedido, projetos, BuscaResposta.Erro.FINAL_ERRADA);
        }
        String texto = pedido.texto() == null ? "" : pedido.texto();
        return switch (busca.busca(new Busca.Pedido(texto, projeto, inicio.orElse(null), fim.orElse(null), pagina))) {
            // Mandar o formulário sem palavra é só um começo: a página pede uma, sem tratar como erro.
            case Busca.Recusada(Busca.Problema problema) when problema == Busca.Problema.SEM_PALAVRA ->
                    pagina(HttpStatus.OK, BuscaResposta.de(pedido, projetos, BuscaResposta.Erro.de(problema), null));
            case Busca.Recusada(Busca.Problema problema) -> recusa(pedido, projetos, BuscaResposta.Erro.de(problema));
            case Busca.Achadas achadas when achadas.itens().isEmpty() && pagina > 1 -> throw Endereco.paginaNaoEncontrada();
            case Busca.Achadas achadas -> pagina(HttpStatus.OK,
                    BuscaResposta.de(pedido, projetos, null, BuscaResposta.resultados(pedido, pagina, achadas)));
        };
    }

    private static boolean vazio(String campo) {
        return campo == null || campo.isEmpty();
    }

    private static ModelAndView recusa(BuscaPedido pedido, Map<Long, NomeDoProjeto> projetos, BuscaResposta.Erro erro) {
        return pagina(HttpStatus.BAD_REQUEST, BuscaResposta.de(pedido, projetos, erro, null));
    }

    private static ModelAndView pagina(HttpStatus situacao, BuscaResposta resposta) {
        return new ModelAndView("busca", Map.of("busca", resposta), situacao);
    }
}
