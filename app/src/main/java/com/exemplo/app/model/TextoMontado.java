package com.exemplo.app.model;

import java.util.List;

/**
 * Um texto feito de pedaços de outros, como o caminho que junta a pasta da linha e o que foi escrito no comando. Guarda de onde
 * veio cada pedaço: assim, o que o texto de origem esconde também some dele.
 */
public record TextoMontado(TextoCru texto, List<Recorte> recortes) {

    static final Faixa DOIS_PONTOS = new Faixa(1, 2);

    public record Recorte(Fonte fonte, Faixa faixa) {
    }

    /** De onde vem um pedaço. */
    public enum Fonte {
        /** O comando ou, numa mudança de arquivo, o texto novo. */
        ACAO,
        /** O cwd da linha. */
        PASTA,
        /** A pasta do usuário do computador, para quando a da linha não diz qual é. */
        CASA,
        /** O que nós pomos entre dois pedaços. */
        SINAL
    }

    /** O texto inteiro de cada fonte. A pasta é vazia quando a linha não diz qual é. */
    public record Fontes(TextoCru acao, TextoCru pasta, TextoCru casa) {

        private static final TextoCru SINAIS = new TextoCru("/:");

        TextoCru de(Fonte fonte) {
            return switch (fonte) {
                case ACAO -> acao;
                case PASTA -> pasta;
                case CASA -> casa;
                case SINAL -> SINAIS;
            };
        }
    }
}
