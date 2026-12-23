package com.exemplo.app.service.conversa;

import com.exemplo.app.model.Autor;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** O que uma busca devolve. */
public sealed interface Busca {

    /** Projeto, início e fim nulos não filtram. Os dois dias das pontas contam. */
    record Pedido(String texto, Long projeto, LocalDate inicio, LocalDate fim, int pagina) {
    }

    /** Sem resultado, a lista vem vazia, e também quando não há essa página. */
    record Achadas(List<Item> itens, int total, int paginas) implements Busca {
    }

    /** O pedido tem um problema, que a pessoa pode corrigir. */
    record Recusada(Problema problema) implements Busca {
    }

    enum Problema {
        SEM_PALAVRA,
        TEXTO_LONGO,
        DATAS_TROCADAS
    }

    record Item(String mensagem, String sessao, NomeDoProjeto projeto, Autor autor, LocalDateTime quando,
            List<Pedaco> trecho) {
    }

    /** Um pedaço do trecho: texto puro, que é ou não uma das palavras buscadas. */
    record Pedaco(String texto, boolean destaque) {
    }
}
