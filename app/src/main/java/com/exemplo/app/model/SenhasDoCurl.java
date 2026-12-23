package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha que o curl recebe junto do nome da pessoa, na opção "-u" ou "--user". */
final class SenhasDoCurl {

    /** O docker também tem "-u", sem segredo: "docker run -u 1000:1000". Só conta onde um comando pode começar. */
    private static final Pattern CURL = Pattern.compile("(?:(?<![^\\s;&|(/\\\\\"'`,\\[{>])|(?<=\\\\[nrt]))"
            + "(?:(?<curl>(?i:curl(?:\\.exe)?)(?![\\w.-]))|(?<opcao>-[a-tv-zA-TV-Z0-9#]*+[uU]|--(?:proxy-)?+user(?![\\w-])))"
            + "|[;&|(\\n][ \\t]*+(?:(?:sudo|time|exec|env|then|do|else)[ \\t]++)?+(?<outro>docker|podman)(?=\\s)");
    private static final Pattern PESSOA_E_GRUPO = Pattern.compile("\\\\*+[\"']?+(?:\\d++|\\$\\(id -u\\)|\\$\\w++):(?:\\d++|\\$\\(id -g\\)|\\$\\w++)"
            + "(?=[\\s\"'\\\\]|\\z)");
    private static final int SEM_CURL = -2;

    private final String texto;
    private final Valor valor;
    private final Argumento argumento;
    private final Aspas aspas;
    private final int ultimoSinal;
    private final boolean aspasConfusas;
    private int aspasDoCurl = SEM_CURL;
    private boolean talvezDocker;

    SenhasDoCurl(String texto, boolean caminho) {
        this.texto = texto;
        this.valor = new Valor(texto, caminho);
        this.argumento = new Argumento(valor);
        this.aspas = new Aspas(texto);
        this.ultimoSinal = texto.lastIndexOf(':');
        this.aspasConfusas = TextoDificil.aspasConfusas(texto);
    }

    void marca(Marcas marcas) {
        Matcher achado = CURL.matcher(texto);
        int i = 0;
        while (i <= texto.length() && achado.find(i)) {
            i = achado.end();
            if (achado.group("curl") != null) {
                aspasDoCurl = aspasDoCurl == SEM_CURL ? aspas.ate(achado.start()).abriu() : aspasDoCurl;
            } else if (achado.group("outro") != null) {
                outroComando(achado.start("outro"));
            } else if (aspasDoCurl != SEM_CURL) {
                Faixa senha = senha(achado.start(), i);
                marcas.marca(senha);
                i = Math.max(i, senha.fim());
            }
        }
    }

    /** Dentro de aspas que abriram depois do curl, "; docker" é só um texto que ele recebe. */
    private void outroComando(int inicio) {
        int abriu = aspas.ate(inicio).abriu();
        if (aspasConfusas) {
            talvezDocker = true;
        } else if (abriu == Aspas.NENHUMA || abriu == aspasDoCurl) {
            aspasDoCurl = SEM_CURL;
        }
    }

    private Faixa senha(int opcao, int fim) {
        // Sem ":" dali em diante não há senha, e ler o resto do texto a cada opção travaria.
        if (ultimoSinal < fim) {
            return Faixa.nada(fim);
        }
        int seguinte = argumento.seguinte(opcao, fim);
        int colada = valor.letra(fim) == '=' ? fim + 1 : fim;
        int inicio = seguinte == Argumento.NENHUM ? colada : seguinte;
        int fimDoGrupo = talvezDocker ? valor.fim(PESSOA_E_GRUPO, inicio) : -1;
        if (fimDoGrupo >= 0) {
            return Faixa.nada(fimDoGrupo);
        }
        Faixa pessoa = valor.le(opcao, inicio);
        if (pessoa.equals(Faixa.TUDO)) {
            return pessoa;
        }
        int sinal = texto.indexOf(':', pessoa.inicio(), pessoa.fim());
        return sinal < 0 ? Faixa.nada(pessoa.fim()) : new Faixa(sinal + 1, pessoa.fim());
    }
}
