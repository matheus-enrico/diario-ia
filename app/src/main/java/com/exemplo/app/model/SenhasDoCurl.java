package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha que o curl recebe junto do nome da pessoa, na opção "-u" ou "--user". */
final class SenhasDoCurl {

    private static final Pattern CURL = Pattern.compile("(?=[-cCdp])(?<![^\\s;&|(/\\\\\"'`,\\[])(?:(?<curl>(?i:curl(?:\\.exe)?)(?![\\w.-]))"
            + "|(?<outro>(?:docker|podman)(?=\\s))|(?<opcao>-[a-tv-zA-TV-Z0-9#]*+[uU]|--(?:proxy-)?+user(?![\\w-])))");
    private static final Pattern ANTES_DO_COMANDO = Pattern.compile("(?:sudo|time|exec|env)");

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
            // Dentro de aspas que abriram depois do curl, "curl" e "; docker" são só um texto que ele recebe.
            boolean argumento = aspasDoCurl >= 0 && aspas > aspasDoCurl;
            if (achado.group("opcao") != null) {
                i = aspasDoCurl < 0 ? i : Math.max(i, marcaSenha(achado.start(), i, marcas));
            } else if (!argumento && achado.group("curl") != null) {
                aspasDoCurl = aspas;
            } else if (!argumento && comecaComando(achado.start())) {
                aspasDoCurl = -1;
            }
        }
    }

    /** O docker também tem "-u", sem segredo: "docker run -u 1000:1000". Só conta onde um comando pode começar. */
    private boolean comecaComando(int programa) {
        int i = letras.espacosAntes(programa);
        int palavra = i;
        while (Character.isLetter(letras.letra(palavra - 1)) && i - palavra < 5) {
            palavra--;
        }
        if (letras.fim(ANTES_DO_COMANDO, palavra) == i) {
            i = letras.espacosAntes(palavra);
        }
        return ";&|(\n".indexOf(letras.letra(i - 1)) >= 0 && letras.letra(i - 2) != '\\';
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
            abertas.ate(pessoa);
            palavra = seguinte < 0 ? palavras.le(pessoa, abertas) : argumentos.le(pessoa, fim, abertas);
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
