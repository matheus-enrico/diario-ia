package com.exemplo.app.controller.dto;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.service.diario.Detalhes;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A página de detalhes. O que não há para mostrar vem nulo. */
public record DetalhesResposta(LocalDate data, String dia, Projeto projeto, String titulo, String quantidade, List<Grupo> grupos,
        Paginas paginas) {

    private static final String FORA = "linha=fora";

    public record Projeto(long codigo, String nome, String caminho) {
    }

    /** Só as ações que a linha não conta têm título. */
    public record Grupo(String titulo, List<Item> itens) {
    }

    public record Item(String alvo, List<Acao> acoes) {
    }

    /** O começo só existe quando o detalhe é longo demais para aparecer inteiro de uma vez. */
    public record Acao(String hora, String tipo, String comeco, String detalhe, String resultado) {
    }

    /**
     * A página atual, quantas há, e os endereços das vizinhas.
     *
     * @param fora se são as ações que nenhuma linha conta
     */
    public record Paginas(boolean fora, int atual, int total, String anterior, String seguinte) {
    }

    /** @param escolha a linha ou o aviso, como no endereço: "linha=testes" */
    public static DetalhesResposta de(Detalhes detalhes, long projeto, String escolha) {
        int pagina = detalhes.pagina();
        boolean fora = FORA.equals(escolha);
        String endereco = "/detalhes?dia=" + detalhes.data() + "&projeto=" + projeto + "&" + escolha + "&pagina=";
        return new DetalhesResposta(detalhes.data(), Textos.dia(detalhes.data()),
                new Projeto(projeto, detalhes.projeto().nome(), detalhes.projeto().caminho()),
                fora ? "Fora da contagem" : detalhes.frase(), detalhes.quantidade(), grupos(detalhes.itens()),
                new Paginas(fora, pagina, detalhes.paginas(), pagina == 1 ? null : endereco + (pagina - 1),
                        pagina == detalhes.paginas() ? null : endereco + (pagina + 1)));
    }

    private static List<Grupo> grupos(List<Detalhes.Item> itens) {
        List<Grupo> grupos = new ArrayList<>();
        for (Detalhes.Grupo grupo : Detalhes.Grupo.values()) {
            List<Item> doGrupo = itens.stream().filter(item -> item.grupo() == grupo)
                    .map(item -> new Item(item.alvo(), item.acoes().stream().map(DetalhesResposta::acao).toList())).toList();
            if (!doGrupo.isEmpty()) {
                grupos.add(new Grupo(titulo(grupo), doGrupo));
            }
        }
        return grupos;
    }

    private static String titulo(Detalhes.Grupo grupo) {
        return switch (grupo) {
            case CONTADA -> null;
            case NAO_EXECUTADA -> "Não executadas";
            case SEM_SUCESSO -> "Sem sucesso";
        };
    }

    private static Acao acao(Detalhes.AcaoDoItem acao) {
        return new Acao(Textos.hora(acao.hora()), acao.tipos().stream().map(Textos::tipo).collect(joining(", ")),
                Textos.comeco(acao.detalhe()), acao.detalhe(), Textos.resultado(acao.resultado()));
    }
}
