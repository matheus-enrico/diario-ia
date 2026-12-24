package com.exemplo.app.service.diario;

import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Linha;
import java.time.LocalDate;
import java.util.List;

/** O que a IA fez num dia, e para onde ir a partir dele. */
public record Dia(LocalDate data, List<ItemDeAtencao> avisos, List<Bloco> projetos, Conteudo conteudo, Vizinhos vizinhos) {

    /** Uma linha de "Merece atenção". */
    public record ItemDeAtencao(long projeto, NomeDoProjeto nome, Aviso aviso, String oQueHouve) {
    }

    /**
     * @param mais os pedaços do "E mais", a última linha quando não cabem todas; vazia quando cabem
     * @param foraDaContagem se há ações que nenhuma linha conta
     */
    public record Bloco(long projeto, NomeDoProjeto nome, List<Frase> linhas, List<Frase> mais, boolean foraDaContagem) {
    }

    public record Frase(Linha linha, String texto, Contagem contagem) {
    }

    /** Os dias com ações mais próximos, e o último de todos. Nulo é não ter. */
    public record Vizinhos(LocalDate anterior, LocalDate seguinte, LocalDate ultimo) {
    }

    /** O que há no dia. Sem resumo, diz por quê. */
    public enum Conteudo {
        RESUMO,
        SO_LEITURAS,
        /** Houve ações, mas foram recusadas ou eram alterações de arquivo que não deram certo. */
        NADA_CONTOU,
        DIA_VAZIO,
        DIARIO_VAZIO
    }
}
