package com.exemplo.app.model;

import java.util.List;
import java.util.Locale;

/** Texto sem segredo, o único que o banco aceita. O construtor é fechado: não há como criar um sem passar pela {@link Mascara}. */
public final class TextoSeguro {

    private final String valor;

    private TextoSeguro(String valor) {
        this.valor = valor;
    }

    public static TextoSeguro de(TextoCru texto) {
        return new TextoSeguro(Mascara.esconde(texto.valor(), false));
    }

    /** Num caminho, a barra encerra o segredo: o que vem depois é o nome de outra pasta. */
    public static TextoSeguro deCaminho(TextoCru caminho) {
        return new TextoSeguro(Mascara.esconde(caminho.valor(), true));
    }

    /** O nome de um servidor, em minúsculas. A troca vem antes, porque há chaves que só se reconhecem pelas maiúsculas. */
    public static TextoSeguro deServidor(TextoCru servidor) {
        String seguro = Mascara.esconde(servidor.valor(), true);
        return new TextoSeguro(seguro.toLowerCase(Locale.ROOT).replace(Marcas.OCULTO.toLowerCase(Locale.ROOT), Marcas.OCULTO));
    }

    /** Os nomes de servidor que estão nestas posições de um comando. O que o comando esconde, eles escondem. */
    static List<TextoSeguro> deServidores(TextoCru comando, List<Faixa> servidores) {
        return servidores.isEmpty() ? List.of() : Mascara.esconde(comando.valor(), false, servidores).stream()
                .map(TextoCru::new).map(TextoSeguro::deServidor).toList();
    }

    public String valor() {
        return valor;
    }
}
