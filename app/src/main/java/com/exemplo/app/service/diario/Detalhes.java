package com.exemplo.app.service.diario;

import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.Tipo;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Uma página das ações por trás de uma linha do resumo ou de um aviso, ou de tudo o que nenhuma linha conta. A frase e a quantidade são do que
 * a linha conta, em todas as páginas, e nulas quando ela não conta nada.
 */
public record Detalhes(LocalDate data, NomeDoProjeto projeto, String frase, String quantidade, List<Item> itens, int pagina,
        int paginas) {

    /** De que parte da lista é um item. Só as contadas entram na quantidade. */
    public enum Grupo {
        CONTADA,
        NAO_EXECUTADA,
        SEM_SUCESSO
    }

    /** O que a linha conta: um arquivo, um site ou uma ação. Nas linhas, só arquivo e site contados têm alvo. */
    public record Item(Grupo grupo, String alvo, List<AcaoDoItem> acoes) {
    }

    /** O detalhe é nulo quando só repetiria o alvo do item. */
    public record AcaoDoItem(LocalTime hora, List<Tipo> tipos, String detalhe, Resultado resultado) {
    }
}
