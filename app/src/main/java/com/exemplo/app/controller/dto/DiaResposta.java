package com.exemplo.app.controller.dto;

import com.exemplo.app.service.diario.Dia;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** A página de um dia. O caminho de um projeto é nulo quando o nome basta. */
public record DiaResposta(LocalDate data, String titulo, List<Bloco> projetos, boolean diarioVazio) {

    public record Bloco(long projeto, String nome, String caminho, List<Linha> linhas) {
    }

    public record Linha(String codigo, String frase) {
    }

    public static DiaResposta de(Dia dia) {
        return new DiaResposta(dia.data(), Textos.dia(dia.data()), dia.projetos().stream()
                .map(bloco -> new Bloco(bloco.projeto(), bloco.nome().nome(), bloco.nome().caminho(), bloco.linhas().stream()
                        .map(linha -> new Linha(linha.linha().name().toLowerCase(Locale.ROOT), linha.texto())).toList()))
                .toList(), dia.diarioVazio());
    }
}
