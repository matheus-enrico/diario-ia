package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha que o curl recebe junto do nome da pessoa, na opção "-u" ou "--user". */
final class SenhasDoCurl {

    /** O docker também tem "-u", sem segredo: "docker run -u 1000:1000". Só conta onde um comando pode começar. */
    private static final Pattern CURL = Pattern.compile("(?=[-cCdp])(?:(?<curl>(?<![^\\s;&|(/\"'`,\\[])(?i:curl(?:\\.exe)?)(?![\\w.-]))"
            + "|(?<outro>(?<=[;&|(\\n\"'`]\\s{0,8}(?:(?:sudo|time|exec|env)\\s{1,3})?)(?:docker|podman)(?=\\s))"
            + "|(?<opcao>(?<![^\\s;&|(\"'`,\\[])(?:-[a-tv-zA-TV-Z0-9#]*+[uU]|--(?:proxy-)?+user(?![\\w-]))))");

    private final Letras letras;
    private final Palavras palavras;
    private final Argumentos argumentos;
    private final AspasAbertas abertas;

    SenhasDoCurl(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.argumentos = new Argumentos(letras, palavras);
        this.abertas = new AspasAbertas(letras);
    }

    void marca(Marcas marcas) {
        Matcher achado = CURL.matcher(letras.texto());
        int aspasDoCurl = -1;
        int i = 0;
        while (achado.find(i)) {
            i = achado.end();
            int aspas = abertas.ate(achado.start()).quantas();
            if (achado.group("curl") != null) {
                aspasDoCurl = aspas;
            } else if (achado.group("outro") != null) {
                // Dentro de aspas que abriram depois do curl, "; docker" é só um texto que ele recebe.
                aspasDoCurl = aspas > aspasDoCurl ? aspasDoCurl : -1;
            } else if (aspasDoCurl >= 0) {
                i = Math.max(i, marcaSenha(achado.start(), i, marcas));
            }
        }
    }

    /** Devolve até onde o texto já foi visto. */
    private int marcaSenha(int inicio, int fim, Marcas marcas) {
        int fimEntreAspas = argumentos.fimEntreAspas(inicio, abertas);
        int seguinte = argumentos.seguinte(inicio, fim, abertas);
        Faixa palavra;
        int inicioDaPessoa = -1;
        if (seguinte < 0 && fimEntreAspas > fim) {
            palavra = new Faixa(fim, fimEntreAspas);
        } else {
            int pessoa = seguinte < 0 ? (letras.letra(fim) == '=' ? fim + 1 : fim) : seguinte;
            inicioDaPessoa = pessoa;
            palavra = palavras.le(pessoa, abertas.ate(pessoa));
        }
        int sinal = letras.texto().indexOf(':', palavra.inicio(), Math.max(palavra.inicio(), palavra.fim()));
        if (sinal < 0) {
            return palavra.fim();
        }
        // Em {ana:"x y"} e {"ana":"x y"}, as aspas abrem depois da pessoa. Em {"ana:x y"}, a palavra já terminou certa.
        boolean senhaComAspas = palavra.inicio() == inicioDaPessoa || letras.aspa(sinal - 1) != null;
        Faixa senha = senhaComAspas ? palavras.le(sinal + 1, abertas) : new Faixa(sinal + 1, palavra.fim());
        marcas.marca(senha);
        return Math.max(palavra.fim(), senha.fim());
    }
}
