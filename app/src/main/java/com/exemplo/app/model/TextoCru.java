package com.exemplo.app.model;

/** Texto como veio do registro. Pode ter segredo: só a {@link Mascara} o transforma em algo que o banco aceita. */
public record TextoCru(String valor) {

    @Override
    public String toString() {
        return "[texto cru]";
    }
}
