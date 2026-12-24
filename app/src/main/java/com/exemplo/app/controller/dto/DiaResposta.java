package com.exemplo.app.controller.dto;

import com.exemplo.app.model.Contagem;
import com.exemplo.app.service.diario.Dia;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** A página de um dia. O que não há para mostrar vem nulo: caminho, explicação, dia vizinho e último dia. */
public record DiaResposta(LocalDate data, Titulo titulo, List<Aviso> avisos, List<Bloco> projetos, String explicacao, LocalDate anterior,
        LocalDate seguinte, Ultimo ultimo) {

    /** @param resumo o dia da semana e, se houver, quantos projetos e avisos */
    public record Titulo(String nome, String resumo, String porExtenso) {
    }

    /** @param nome o do projeto, por extenso */
    public record Aviso(long projeto, String codigo, String nome, String oQueHouve) {

        public String frase() {
            return nome + ": " + oQueHouve;
        }
    }

    public record Bloco(long projeto, String nome, String caminho, List<Linha> linhas, List<Linha> mais, boolean foraDaContagem) {
    }

    /**
     * @param numero o que a página mostra em tamanho grande; nulo nas linhas menores
     * @param testes só na linha dos testes
     */
    public record Linha(String codigo, String frase, Integer numero, Testes testes) {
    }

    public record Testes(int total, int falharam, int passaram) {
    }

    public record Ultimo(LocalDate data, String titulo) {
    }

    /** @param lendo se a página já conta algo sobre a leitura, que explica melhor por que o diário está vazio */
    public static DiaResposta de(Dia dia, LocalDate hoje, boolean lendo) {
        Dia.Vizinhos vizinhos = dia.vizinhos();
        return new DiaResposta(dia.data(), titulo(dia, hoje), dia.avisos().stream().map(aviso ->
                new Aviso(aviso.projeto(), aviso.aviso().name().toLowerCase(Locale.ROOT), aviso.nome().porExtenso(),
                        aviso.oQueHouve())).toList(), dia.projetos().stream().map(DiaResposta::bloco).toList(),
                explicacao(dia.conteudo(), lendo), vizinhos.anterior(), vizinhos.seguinte(),
                dia.conteudo() == Dia.Conteudo.DIA_VAZIO
                        ? new Ultimo(vizinhos.ultimo(), Textos.dia(vizinhos.ultimo())) : null);
    }

    private static Titulo titulo(Dia dia, LocalDate hoje) {
        return new Titulo(Textos.diaCurto(dia.data(), hoje), Textos.diaDaSemana(dia.data().getDayOfWeek())
                + quantos(dia.projetos().size(), "projeto") + quantos(dia.avisos().size(), "aviso"), Textos.dia(dia.data()));
    }

    private static String quantos(int quantos, String nome) {
        return quantos == 0 ? "" : ", " + quantos + " " + nome + (quantos == 1 ? "" : "s");
    }

    private static Bloco bloco(Dia.Bloco bloco) {
        return new Bloco(bloco.projeto(), bloco.nome().nome(), bloco.nome().caminho(), linhas(bloco.linhas()),
                linhas(bloco.mais()), bloco.foraDaContagem());
    }

    private static List<Linha> linhas(List<Dia.Frase> frases) {
        return frases.stream().map(DiaResposta::linha).toList();
    }

    private static Linha linha(Dia.Frase frase) {
        Contagem contagem = frase.contagem();
        String codigo = frase.linha().name().toLowerCase(Locale.ROOT);
        return switch (frase.linha()) {
            case ARQUIVOS -> new Linha(codigo, frase.texto(), contagem.unidades(), null);
            case TESTES -> new Linha(codigo, frase.texto(), contagem.unidades(),
                    new Testes(contagem.unidades(), contagem.falharam(), contagem.passaram()));
            default -> new Linha(codigo, frase.texto(), null, null);
        };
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
