package com.exemplo.app.controller.dto;

import com.exemplo.app.service.diario.Dia;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** A página de um dia. O que não há para mostrar vem nulo: caminho, explicação, dia vizinho e último dia. */
public record DiaResposta(LocalDate data, String titulo, List<Aviso> avisos, List<Bloco> projetos, String explicacao, LocalDate anterior,
        LocalDate seguinte, Ultimo ultimo) {

    /** @param nome o do projeto, por extenso */
    public record Aviso(long projeto, String codigo, String nome, String oQueHouve) {

        public String frase() {
            return nome + ": " + oQueHouve;
        }
    }

    public record Bloco(long projeto, String nome, String caminho, List<Linha> linhas, List<Linha> mais, boolean foraDaContagem) {
    }

    public record Linha(String codigo, String frase) {
    }

    public record Ultimo(LocalDate data, String titulo) {
    }

    /** @param lendo se a página já conta algo sobre a leitura, que explica melhor por que o diário está vazio */
    public static DiaResposta de(Dia dia, boolean lendo) {
        Dia.Vizinhos vizinhos = dia.vizinhos();
        return new DiaResposta(dia.data(), Textos.dia(dia.data()), dia.avisos().stream().map(aviso ->
                new Aviso(aviso.projeto(), aviso.aviso().name().toLowerCase(Locale.ROOT), aviso.nome().porExtenso(),
                        aviso.oQueHouve())).toList(), dia.projetos().stream().map(DiaResposta::bloco).toList(),
                explicacao(dia.conteudo(), lendo), vizinhos.anterior(), vizinhos.seguinte(),
                dia.conteudo() == Dia.Conteudo.DIA_VAZIO
                        ? new Ultimo(vizinhos.ultimo(), Textos.dia(vizinhos.ultimo())) : null);
    }

    private static Bloco bloco(Dia.Bloco bloco) {
        return new Bloco(bloco.projeto(), bloco.nome().nome(), bloco.nome().caminho(), linhas(bloco.linhas()),
                linhas(bloco.mais()), bloco.foraDaContagem());
    }

    private static List<Linha> linhas(List<Dia.Frase> frases) {
        return frases.stream().map(frase -> new Linha(frase.linha().name().toLowerCase(Locale.ROOT), frase.texto())).toList();
    }

    private static String explicacao(Dia.Conteudo conteudo, boolean lendo) {
        return switch (conteudo) {
            case RESUMO -> null;
            case SO_LEITURAS -> "Neste dia, a IA só leu arquivos.";
            case NADA_CONTOU -> "Nada deste dia entrou no resumo: tirando as leituras, o que a IA tentou foi recusado, "
                    + "não deu certo ou ficou sem resultado.";
            case DIA_VAZIO -> "Nenhuma ação neste dia.";
            case DIARIO_VAZIO -> lendo ? null : "Nenhuma ação encontrada nos registros.";
        };
    }
}
