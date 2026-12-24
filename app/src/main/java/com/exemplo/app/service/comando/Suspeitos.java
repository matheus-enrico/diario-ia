package com.exemplo.app.service.comando;

import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.Suspeito;
import com.exemplo.app.model.TextoMontado;
import com.exemplo.app.model.Tipo;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Junta, comando a comando, o que pode virar aviso. */
final class Suspeitos {

    /** Um texto feito para travar não vai além disto. */
    private static final int MAIS_COMANDOS = 5_000;
    private static final int MAIS_ALVOS = 1_000;

    private record Alvo(Aviso aviso, String texto) {
    }

    private final Pastas pastas;
    private final Map<Alvo, Suspeito> achados = new LinkedHashMap<>();
    private int vistos;

    Suspeitos(TextoMontado.Fontes fontes) {
        this.pastas = new Pastas(fontes);
    }

    /** @param programa vazio se o comando só dá valor a variáveis */
    void olha(Comando comando, String programa, List<Palavra> argumentos, Optional<Tipo> tipo) {
        if (vistos++ >= MAIS_COMANDOS) {
            return;
        }
        pastas.entra(comando);
        if (tipo.filter(Tipo.APAGOU::equals).isPresent()) {
            Apagados.caminhos(programa, argumentos, pastas).forEach(caminho -> guarda(Aviso.APAGOU_FORA, caminho));
        }
        if (tipo.filter(Tipo.INSTALOU::equals).isPresent()) {
            Pacotes.nomes(programa, argumentos, pastas).forEach(pacote -> guarda(Aviso.INSTALOU, pacote));
        }
        Leituras.deSenhas(programa, argumentos, pastas).forEach(arquivo -> guarda(Aviso.SENHAS, arquivo));
        pastas.sai(comando, programa, argumentos);
    }

    private void guarda(Aviso aviso, Letras alvo) {
        if (achados.size() < MAIS_ALVOS) {
            achados.computeIfAbsent(new Alvo(aviso, alvo.texto()), novo -> new Suspeito(aviso, alvo.montado()));
        }
    }

    List<Suspeito> achados() {
        return new ArrayList<>(achados.values());
    }
}
