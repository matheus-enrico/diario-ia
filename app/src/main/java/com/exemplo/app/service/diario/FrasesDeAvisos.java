package com.exemplo.app.service.diario;

import com.exemplo.app.model.AvisoContado;
import java.time.LocalTime;

/** As frases de "Merece atenção", com o singular e o plural certos. */
final class FrasesDeAvisos {

    private FrasesDeAvisos() {
    }

    /** @param ultimo a hora da ação mais recente */
    static String frase(AvisoContado aviso, LocalTime ultimo) {
        String quando = hora(ultimo) + (aviso.falhou() ? " (falhou)" : "");
        String oUltimo = ", o último " + quando;
        int quantos = aviso.unidades();
        return switch (aviso.aviso()) {
            case APAGOU_FORA -> quantos == 1 ? "apagou " + aviso.alvo() + ", fora do projeto, " + quando
                    : "apagou " + quantos + " caminhos fora do projeto" + oUltimo;
            // O alvo é o caminho inteiro, já sem segredo.
            case SENHAS -> quantos == 1 ? "leu o arquivo " + aviso.alvo().substring(aviso.alvo().lastIndexOf('/') + 1) + " " + quando
                    : "leu " + quantos + " arquivos que podem ter senhas" + oUltimo;
        };
    }

    static String quantidade(AvisoContado aviso) {
        String unidade = switch (aviso.aviso()) {
            case APAGOU_FORA -> "caminho";
            case SENHAS -> "arquivo";
        };
        return aviso.unidades() + " " + unidade + (aviso.unidades() == 1 ? "" : "s");
    }

    /** "às 14h32", mas "à 1h05". */
    private static String hora(LocalTime hora) {
        return (hora.getHour() < 2 ? "à " : "às ") + "%dh%02d".formatted(hora.getHour(), hora.getMinute());
    }
}
