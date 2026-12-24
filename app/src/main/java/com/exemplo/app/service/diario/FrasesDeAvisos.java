package com.exemplo.app.service.diario;

import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.AvisoContado;
import java.time.LocalTime;

/** As frases de "Merece atenção", com o singular e o plural certos. */
final class FrasesDeAvisos {

    private FrasesDeAvisos() {
    }

    /** @param ultimo a hora da ação mais recente */
    static String frase(AvisoContado aviso, LocalTime ultimo) {
        // Nos testes, falhar é o próprio aviso.
        String quando = hora(ultimo) + (aviso.falhou() && aviso.aviso() != Aviso.TESTES_FALHANDO ? " (falhou)" : "");
        return aviso.unidades() == 1 ? um(aviso) + " " + quando : varios(aviso) + " " + quando;
    }

    private static String um(AvisoContado aviso) {
        String alvo = aviso.alvo();
        return switch (aviso.aviso()) {
            case APAGOU_FORA -> "apagou " + alvo + ", fora do projeto,";
            case INSTALOU -> "instalou " + alvo;
            // O alvo é o caminho inteiro, já sem segredo.
            case SENHAS -> "leu o arquivo " + alvo.substring(alvo.lastIndexOf('/') + 1);
            case TESTES_FALHANDO -> "terminou com testes falhando";
        };
    }

    private static String varios(AvisoContado aviso) {
        String quantos = quantidade(aviso);
        return switch (aviso.aviso()) {
            case APAGOU_FORA -> "apagou " + quantos + " fora do projeto, o último";
            case INSTALOU -> "instalou " + quantos + ", o último";
            case SENHAS -> "leu " + quantos + " que podem ter senhas, o último";
            case TESTES_FALHANDO -> "terminou " + quantos + " com testes falhando, a última";
        };
    }

    static String quantidade(AvisoContado aviso) {
        boolean um = aviso.unidades() == 1;
        return aviso.unidades() + " " + switch (aviso.aviso()) {
            case APAGOU_FORA -> um ? "caminho" : "caminhos";
            case INSTALOU -> um ? "pacote" : "pacotes";
            case SENHAS -> um ? "arquivo" : "arquivos";
            case TESTES_FALHANDO -> um ? "sessão" : "sessões";
        };
    }

    /** "às 14h32", mas "à 1h05". */
    private static String hora(LocalTime hora) {
        return (hora.getHour() < 2 ? "à " : "às ") + "%dh%02d".formatted(hora.getHour(), hora.getMinute());
    }
}
