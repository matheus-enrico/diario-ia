package com.exemplo.app.service.diario;

import com.exemplo.app.model.Periodo;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.stereotype.Component;

/** Os dias como o computador os conta. O banco só conhece instantes: o dia é calculado a cada pedido. */
@Component
class Calendario {

    private final Clock relogio;

    Calendario(Clock relogio) {
        this.relogio = relogio;
    }

    LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    LocalDate dia(Instant instante) {
        return LocalDate.ofInstant(instante, relogio.getZone());
    }

    /** Com horário de verão, um dia pode não ter 24 horas nem começar à meia-noite. */
    Periodo periodo(LocalDate dia) {
        return new Periodo(dia.atStartOfDay(relogio.getZone()).toInstant(),
                dia.plusDays(1).atStartOfDay(relogio.getZone()).toInstant());
    }

    LocalTime hora(Instant instante) {
        return LocalTime.ofInstant(instante, relogio.getZone());
    }
}
