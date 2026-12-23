package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha que o curl recebe junto do nome da pessoa, na opção "-u" ou "--user". */
final class SenhasDoCurl {

    /** Além disto, na dúvida, o texto continua sendo do curl. */
    private static final int MAIOR_COMANDO = 10_000;

    /**
     * Só a senha do curl: em "docker run -u 1000:1000" não há segredo. A pessoa pode vir entre aspas, com a senha dentro ou
     * fora delas, ou ser o texto seguinte de uma lista.
     */
    private static final Pattern PESSOA_DO_CURL = Pattern.compile("(?=[-cdp])(?<![^\\s;&|(/\"'`])(?:(?<programa>curl|docker|podman)"
            + "(?=[\\s\"'`\\\\])|(?:-[a-tv-zA-TV-Z]*+[uU]|--(?:proxy-)?+user(?=[\\s=\"'`\\\\]))"
            + "(?:\\\\*+[\"'`]\\s*+,\\s*+|(?:[ \\t=]|\\\\\\r?+\\n)*+)"
            + "(?:(?<abre>\\\\*+[\"'`])[^:\\n\"'`]{0,128}+|[^\\s:\"'`]{0,128}+)(?<fecha>[\"'`])?+:)");

    private final String texto;
    private final Valor valor;

    SenhasDoCurl(String texto, Valor valor) {
        this.texto = texto;
        this.valor = valor;
    }

    void marca(Marcas marcas) {
        Matcher achado = PESSOA_DO_CURL.matcher(texto);
        int curl = -1;
        int i = 0;
        while (achado.find(i)) {
            i = achado.end();
            if (achado.group("programa") == null) {
                Faixa segredo = curl < 0 ? new Faixa(i, i) : senhaDoCurl(achado);
                marcas.marca(segredo);
                i = Math.max(i, segredo.fim());
            } else if ("curl".equals(achado.group("programa"))) {
                curl = i;
            } else if (curl >= 0 && comecaComando(curl, achado.start())) {
                curl = -1;
            }
        }
    }

    /** Se um programa está no lugar de um comando novo, e não dentro de um texto do curl: {@code -d "usa docker"}. */
    private boolean comecaComando(int curl, int programa) {
        int antes = programa;
        while (antes > curl && (valor.letra(antes - 1) == ' ' || valor.letra(antes - 1) == '\t')) {
            antes--;
        }
        return ";&|(\n".indexOf(valor.letra(antes - 1)) >= 0 && programa - curl < MAIOR_COMANDO && !dentroDeAspas(curl, programa);
    }

    /** Em 'ana:minha senha', as aspas abrem antes do nome da pessoa. */
    private Faixa senhaDoCurl(Matcher achado) {
        int inicio = achado.end();
        if (achado.group("abre") == null || achado.group("fecha") != null) {
            return valor.le(inicio);
        }
        return new Faixa(inicio, Math.max(inicio, valor.le(achado.start("abre")).fim()));
    }

    /** Se as aspas abertas entre as duas posições ainda não fecharam. */
    private boolean dentroDeAspas(int inicio, int fim) {
        char aberta = 0;
        for (int i = inicio; i < fim; i++) {
            char letra = valor.letra(i);
            if (letra == '\\') {
                i += valor.barras(i);
            } else if (aberta == 0 && Valor.aspas(letra)) {
                aberta = letra;
            } else if (letra == aberta) {
                aberta = 0;
            }
        }
        return aberta != 0;
    }
}
