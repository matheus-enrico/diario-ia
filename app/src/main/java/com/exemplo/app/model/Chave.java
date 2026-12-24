package com.exemplo.app.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Os 128 primeiros bits do SHA-256: reconhece um valor sem guardar o valor. */
public record Chave(String valor) {

    private static final int BYTES = 16;

    public static Chave de(TextoCru texto) {
        return de(texto.valor().getBytes(StandardCharsets.UTF_8));
    }

    public static Chave de(byte[] conteudo) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(conteudo);
            return new Chave(HexFormat.of().formatHex(resumo, 0, BYTES));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Este Java não tem SHA-256", e);
        }
    }
}
