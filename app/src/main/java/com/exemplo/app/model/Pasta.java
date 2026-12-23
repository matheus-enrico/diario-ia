package com.exemplo.app.model;

/** A pasta de um projeto: a chave reconhece, o caminho mascarado só serve para mostrar. */
public record Pasta(Chave chave, TextoSeguro caminho) {

    public static Pasta de(TextoCru cwd) {
        String caminho = cwd.valor();
        int fim = caminho.length();
        while (fim > 1 && caminho.charAt(fim - 1) == '/') {
            fim--;
        }
        TextoCru normalizado = new TextoCru(caminho.substring(0, fim));
        return new Pasta(Chave.de(normalizado), TextoSeguro.deCaminho(normalizado));
    }
}
