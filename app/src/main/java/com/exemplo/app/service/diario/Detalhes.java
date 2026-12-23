package com.exemplo.app.service.diario;

import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Tipo;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** As ações por trás de uma linha do resumo. A frase e a quantidade são nulas quando não há nada nela. */
public record Detalhes(LocalDate data, NomeDoProjeto projeto, String frase, String quantidade, List<Item> itens) {

    /** O que a linha conta: um arquivo, um site ou uma ação. Só arquivo e site têm alvo. */
    public record Item(String alvo, List<AcaoDoItem> acoes) {
    }

    /** O detalhe é nulo quando só repetiria o alvo do item. */
    public record AcaoDoItem(LocalTime hora, Tipo tipo, String detalhe, Resultado resultado) {
    }
}
