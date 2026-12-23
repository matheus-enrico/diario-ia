package com.exemplo.app.model;

import java.util.Locale;
import java.util.Optional;

/** Uma ação pronta para guardar. Só arquivo e site têm chave: o resto conta por ação. */
public record Acao(Identificador codigo, Tipo tipo, TextoSeguro detalhe, Optional<Chave> chave) {

    public static Acao de(Uso uso) {
        TextoCru detalhe = uso.detalhe();
        return switch (uso.tipo()) {
            case OUTRO -> new Acao(uso.codigo(), uso.tipo(), TextoSeguro.de(detalhe), Optional.empty());
            // A chave sai do valor cru: com segredos trocados, dois arquivos diferentes pareceriam um só.
            case ACESSOU_SITE -> new Acao(uso.codigo(), uso.tipo(), TextoSeguro.deServidor(detalhe),
                    Optional.of(Chave.de(new TextoCru(detalhe.valor().toLowerCase(Locale.ROOT)))));
            default -> new Acao(uso.codigo(), uso.tipo(), TextoSeguro.deCaminho(detalhe), Optional.of(Chave.de(detalhe)));
        };
    }
}
