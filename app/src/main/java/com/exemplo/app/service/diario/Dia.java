package com.exemplo.app.service.diario;

import com.exemplo.app.model.Linha;
import java.time.LocalDate;
import java.util.List;

/** O que a IA fez num dia. O diário vazio não tem ação em dia nenhum. */
public record Dia(LocalDate data, List<Bloco> projetos, boolean diarioVazio) {

    public record Bloco(long projeto, NomeDoProjeto nome, List<Frase> linhas) {
    }

    public record Frase(Linha linha, String texto) {
    }
}
