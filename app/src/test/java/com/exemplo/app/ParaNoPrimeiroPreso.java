package com.exemplo.app;

import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

/**
 * Se um teste ficou preso, os seguintes também ficariam, cada um até o limite, e a suíte levaria horas. Depois do primeiro,
 * todos falham na hora, dizendo por quê. O limite está em junit-platform.properties.
 */
public class ParaNoPrimeiroPreso implements BeforeAllCallback, BeforeEachCallback, TestWatcher {

    private static volatile String preso;

    @Override
    public void beforeAll(ExtensionContext classe) {
        falhaSeHouvePreso();
    }

    @Override
    public void beforeEach(ExtensionContext teste) {
        falhaSeHouvePreso();
    }

    @Override
    public void testFailed(ExtensionContext teste, Throwable causa) {
        if (causa instanceof TimeoutException) {
            preso = teste.getRequiredTestClass().getSimpleName() + ", " + teste.getDisplayName();
        }
    }

    private static void falhaSeHouvePreso() {
        if (preso != null) {
            throw new AssertionError("Não rodou, porque outro teste ficou preso: " + preso);
        }
    }
}
