package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha que o curl recebe junto do nome da pessoa, na opção "-u" ou "--user". */
final class SenhasDoCurl {

    /** Antes do "u" só vêm letras de opções sem valor: em {@code -DbaseUrl}, o que vem depois do "D" é o valor dele. */
    private static final Pattern CURL = Pattern.compile("(?:(?<![^\\s;&|(/\\\\\"'`,\\[{>])|(?<=\\\\[nrt]))"
            + "(?:(?<curl>(?i:curl(?:\\.exe)?)(?![\\w.-]))|-[0-9#aBfgGiIjJklLMnNOpqRsSvVZ]*+[uU]|--(?:proxy-)?+user(?![\\w-]))");
    /** Só há senha se a palavra da opção chega a um ":". Entre aspas, ela pode ter espaços. Em "+%H:%M", é a hora do date. */
    private static final Pattern PESSOA = Pattern.compile("(?!\\\\*+[\"']?+\\+[\"']?+%)(?:\\$\\([^():]*+\\)|`[^`:]*+`|\\\\*+\"[^\":]*+\"|\\\\*+'[^':]*+'"
            + "|\\\\[^\"']|[^\\s\"':]){0,200}+(?:\\\\*+\"[^\":]*+|\\\\*+'[^':]*+)?+:");
    /** O docker também tem "-u", sem segredo. */
    private static final Pattern PESSOA_E_GRUPO = Pattern.compile("\\\\*+[\"']?+(?:\\d++|\\$\\(id -u\\)|\\$\\w++):(?:\\d++|\\$\\(id -g\\)|\\$\\w++)"
            + "(?=[\\s\"'\\\\]|\\z)");

    private final String texto;
    private final Valor valor;
    private final Argumento argumento;
    private final ComandoDoCurl comando;
    private final int ultimoSinal;

    SenhasDoCurl(String texto, boolean caminho) {
        this.texto = texto;
        this.valor = new Valor(texto, caminho);
        this.argumento = new Argumento(valor);
        this.comando = new ComandoDoCurl(texto);
        this.ultimoSinal = texto.lastIndexOf(':');
    }

    void marca(Marcas marcas) {
        Matcher achado = CURL.matcher(texto);
        int i = 0;
        while (!marcas.tudo() && i <= texto.length() && achado.find(i)) {
            i = achado.end();
            if (achado.group("curl") != null) {
                comando.comeca(achado.start());
            } else if (!comando.ate(achado.start()).acabou()) {
                Faixa senha = senha(achado.start(), i);
                marcas.marca(senha);
                i = Math.max(i, senha.fim());
            }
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
        if (!valor.comeca(PESSOA, inicio)) {
            return Faixa.nada(fim);
        }
        int fimDoGrupo = comando.talvezAcabou() ? valor.fim(PESSOA_E_GRUPO, inicio) : -1;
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
