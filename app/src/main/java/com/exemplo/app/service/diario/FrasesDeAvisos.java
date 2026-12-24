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
            case INSTALOU -> quantos == 1 ? "instalou " + aviso.alvo() + " " + quando : "instalou " + quantos + " pacotes" + oUltimo;
            // O alvo é o caminho inteiro, já sem segredo.
            case SENHAS -> quantos == 1 ? "leu o arquivo " + aviso.alvo().substring(aviso.alvo().lastIndexOf('/') + 1) + " " + quando
                    : "leu " + quantos + " arquivos que podem ter senhas" + oUltimo;
            // Aqui, falhar é o próprio aviso.
            case TESTES_FALHANDO -> quantos == 1 ? "terminou com testes falhando " + hora(ultimo)
                    : "terminou " + quantos + " sessões com testes falhando, a última " + hora(ultimo);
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
