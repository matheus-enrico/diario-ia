package com.exemplo.app.service.conversa;

import com.exemplo.app.model.Autor;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.time.LocalDateTime;
import java.util.List;

/** Um pedaço de uma conversa em volta de uma mensagem, em ordem, e se há mais para cada lado. */
public record Conversa(NomeDoProjeto projeto, List<Item> mensagens, boolean maisAntes, boolean maisDepois) {

    public record Item(String mensagem, Autor autor, LocalDateTime quando, String texto, boolean escolhida) {
    }
}
