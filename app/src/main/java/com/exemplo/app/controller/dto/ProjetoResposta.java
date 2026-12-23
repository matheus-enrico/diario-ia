package com.exemplo.app.controller.dto;

import com.exemplo.app.service.diario.ProjetoDoDiario;

/** Uma linha da página inicial. Sem caminho, a página mostra só o nome. */
public record ProjetoResposta(String nome, String caminho, String total) {

    public static ProjetoResposta de(ProjetoDoDiario projeto) {
        return new ProjetoResposta(projeto.nome(), projeto.caminho(), projeto.total());
    }
}
