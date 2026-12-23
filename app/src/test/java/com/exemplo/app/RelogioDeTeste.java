package com.exemplo.app;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Primary;

/** O relógio e o fuso do computador, escolhidos pelo teste. */
@Primary
public class RelogioDeTeste extends Clock {

    private static final Instant AGORA = Instant.parse("2026-12-23T18:00:00Z");

    private Instant agora = AGORA;
    private ZoneId fuso = ZoneOffset.UTC;

    public void volta() {
        marca(AGORA, ZoneOffset.UTC);
    }

    public void marca(Instant instante, ZoneId zona) {
        agora = instante;
        fuso = zona;
    }

    @Override
    public ZoneId getZone() {
        return fuso;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(agora, zona);
    }

    @Override
    public Instant instant() {
        return agora;
    }
}
