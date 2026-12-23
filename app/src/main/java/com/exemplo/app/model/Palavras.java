package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * Lê uma palavra como o terminal a leria: pedaços soltos e pedaços entre aspas, grudados, até um espaço, um separador ou as
 * aspas que já estavam abertas. É o único lugar que sabe onde uma palavra termina, e todas as formas de segredo o usam.
 */
final class Palavras {

    private static final String SEPARADORES = "&|;,";
    private static final String PONTUACAO = ".,;:)]}>\"'`\\";
    private static final String TIPOS_DE_ASPAS = "\"'`";

    /** "&nome=", ";User Id=" ou ",nome:": o que vem depois do separador é outro campo. */
    private static final Pattern OUTRO_CAMPO = Pattern.compile("[&;,][\\w.-]{1,40}+=[^=\\s]|;[\\w .-]{1,40}+=[^=\\s]"
            + "|,[\\w.-]{1,40}+:|,[\"'\\\\]");
    /**
     * Um comando conhecido, ou o caminho de um programa, e mais alguma coisa: ";rm -rf". Em ";xy ls" não dá para saber se
     * "xy" é um comando ou o fim da senha, e é mais seguro esconder.
     */
    private static final Pattern OUTRO_COMANDO = Pattern.compile("[&;|](?:(?:cd|ls|rm|cp|mv|ln|sh|bash|zsh|echo|printf|cat|tee|tail|head"
            + "|grep|rg|sed|awk|sort|uniq|wc|tr|cut|xargs|find|mkdir|rmdir|touch|chmod|chown|export|source|env|exec|eval|exit|set|unset"
            + "|test|sleep|time|kill|sudo|git|mvn|mvnw|gradle|java|javac|npm|npx|pnpm|yarn|node|deno|bun|python|pip|uv|ruby|cargo|rustc"
            + "|go|make|cmake|dotnet|docker|podman|kubectl|helm|terraform|aws|curl|wget|ssh|scp|rsync|psql|mysql|sqlite|redis-cli"
            + "|mongosh|tar|unzip|zip|jq|open|code|systemctl|apt|brew)[\\d.]{0,5}+|(?:\\.{1,2}|~|/usr|/bin|/opt)/[\\w./-]{1,100}+)"
            + "[ \\t]++[^\\s;&|]");

    private final Letras letras;
    private final boolean caminho;
    private final boolean comCampos;
    /** Para cada tipo de aspas, o maior nível que já se sabe não fechar mais até o fim do texto, e a partir de onde. */
    private final int[] semFim = {-1, -1, -1};
    private final int[] semFimDesde = {0, 0, 0};

    /** @param comCampos se "nome=" ou "nome:" depois de um separador começa outro campo, e não faz parte da palavra */
    Palavras(Letras letras, boolean caminho, boolean comCampos) {
        this.letras = letras;
        this.caminho = caminho;
        this.comCampos = comCampos;
    }

    /** O conteúdo da palavra, sem as aspas das pontas. */
    Faixa le(int inicio, AspasAbertas fora) {
        Aspa abre = letras.aspa(inicio);
        if (abre == null) {
            return le(inicio, inicio, fora);
        }
        if (fora.fecha(abre) && abre.inicio() == inicio) {
            return fora.encerra(abre) ? new Faixa(inicio, inicio) : le(abre.fim(), abre.fim(), fora);
        }
        Aspa fecha = fechamento(abre, fora);
        if (fecha == null) {
            return new Faixa(abre.fim(), Math.min(letras.fimDaLinha(abre.fim()), fimSemFechar(abre, fora)));
        }
        return continua(fecha, fora) ? grudada(abre.fim(), fecha, fora) : new Faixa(abre.fim(), fecha.inicio());
    }

    /** O que vem grudado depois das aspas que fecham, como em {@code "abc"def}, ainda é da mesma palavra. */
    private Faixa grudada(int inicio, Aspa fecha, AspasAbertas fora) {
        int fim = le(fecha.inicio(), fecha.fim(), fora).fim();
        return new Faixa(inicio, fim);
    }

    /** Lê a partir de uma posição que já está dentro da palavra. A pontuação do fim é da frase, e fica de fora. */
    Faixa le(int inicio, int aPartirDe, AspasAbertas fora) {
        int fim = aPartirDe;
        int menor = inicio;
        while (!termina(fim, fora)) {
            Aspa aspa = letras.aspa(fim);
            Aspa fecha = aspa == null ? null : pedaco(aspa, fora);
            if (fecha != null) {
                menor = fecha.inicio();
                fim = fecha.fim();
            } else {
                fim = aspa == null ? depoisDaLetra(fim, fora) : aspa.fim();
            }
        }
        fim = Math.min(fim, letras.tamanho());
        while (fim > menor && PONTUACAO.indexOf(letras.letra(fim - 1)) >= 0) {
            fim--;
        }
        return new Faixa(inicio, fim);
    }

    /** As aspas que fecham um pedaço no meio da palavra, na mesma linha. Nulo se ele não abre ali. */
    private Aspa pedaco(Aspa abre, AspasAbertas fora) {
        if (fora.fecha(abre) || abre.nivel() > 0 && fora.nenhuma()) {
            return null;
        }
        Aspa fecha = fechamento(abre, fora);
        return fecha != null && letras.mesmaLinha(abre.fim(), fecha.inicio()) ? fecha : null;
    }

    /** Depois de barras em número ímpar, a letra seguinte é da palavra, mesmo que seja um espaço. */
    private int depoisDaLetra(int i, AspasAbertas fora) {
        int barras = letras.barras(i);
        if (barras == 0) {
            return i + 1;
        }
        return fora.barrasDeDentro(barras) % 2 == 0 || letras.letra(i + barras) == '\n' ? i + barras : i + barras + 1;
    }

    private boolean termina(int i, AspasAbertas fora) {
        char letra = letras.letra(i);
        if (letra == '\\' || Aspa.aspas(letra)) {
            Aspa aspa = letras.aspa(i);
            return aspa != null && fora.encerra(aspa);
        }
        return encerra(letra) || letra == ')' && fora.noParentese()
                || SEPARADORES.indexOf(letra) >= 0 && separa(i);
    }

    private boolean encerra(char letra) {
        return Character.isWhitespace(letra) || caminho && letra == '/';
    }

    /** Um separador no meio de letras pode ser parte da senha: "ab;cd". */
    private boolean separa(int i) {
        return letras.espaco(i + 1) || letras.letra(i + 1) == letras.letra(i) || comCampos && letras.comeca(OUTRO_CAMPO, i)
                || letras.comeca(OUTRO_COMANDO, i);
    }

    private boolean continua(Aspa fecha, AspasAbertas fora) {
        int i = fecha.fim();
        char letra = letras.letra(i);
        Aspa seguinte = letras.aspa(i);
        if (seguinte != null) {
            return !fora.encerra(seguinte);
        }
        if (letra == '\\') {
            return fecha.nivel() == 0 && continuaComBarra(letras.letra(i + 1), fora);
        }
        if (letra == '.' || letra == ':') {
            return !letras.espaco(i + 1) && ".,;:)]}>".indexOf(letras.letra(i + 1)) < 0;
        }
        return !encerra(letra) && (SEPARADORES + ")]}>").indexOf(letra) < 0;
    }

    /** Num texto entre aspas, \n costuma ser quebra de linha, e não um pedaço da palavra. */
    private static boolean continuaComBarra(char seguinte, AspasAbertas fora) {
        return seguinte != '\n' && (fora.nenhuma() || "nrt".indexOf(seguinte) < 0);
    }

    /** As aspas que fecham estas, ou nulo se não houver, ou se as de fora fecharem antes. */
    Aspa fechamento(Aspa abre, AspasAbertas fora) {
        int tipo = TIPOS_DE_ASPAS.indexOf(abre.tipo());
        if (semFim[tipo] >= abre.nivel() && abre.fim() >= semFimDesde[tipo]) {
            return null;
        }
        int i = abre.fim();
        while (i < letras.tamanho()) {
            Aspa aspa = proxima(i);
            if (aspa == null) {
                break;
            }
            if (fecha(abre, aspa, fora)) {
                return abre.simples() ? new Aspa(aspa.posicao(), aspa.posicao(), aspa.tipo(), 0) : aspa;
            }
            if (aspa.tipo() != abre.tipo() && fora.encerra(aspa)) {
                return null;
            }
            i = aspa.fim();
        }
        semFim[tipo] = abre.nivel();
        semFimDesde[tipo] = abre.fim();
        return null;
    }

    private boolean fecha(Aspa abre, Aspa aspa, AspasAbertas fora) {
        if (abre.simples() && aspa.tipo() == '\'') {
            return !fora.escapada(aspa);
        }
        return abre.tipo() == aspa.tipo() && aspa.nivel() <= abre.nivel();
    }

    /** As próximas aspas, ou nulo. As barras são lidas em grupo, para não perder a conta. */
    private Aspa proxima(int inicio) {
        int i = inicio;
        while (i < letras.tamanho()) {
            char letra = letras.letra(i);
            if (Aspa.aspas(letra)) {
                return letras.aspa(i);
            }
            if (letra == '\\') {
                Aspa aspa = letras.aspa(i);
                if (aspa != null) {
                    return aspa;
                }
                i += letras.barras(i);
            } else {
                i++;
            }
        }
        return null;
    }

    /** Até onde vai um texto entre aspas que não fecham: as de fora, se fecharem depois, ou o fim do texto. */
    private int fimSemFechar(Aspa abre, AspasAbertas fora) {
        int fim = letras.fimDaLinha(abre.fim());
        Aspa aspa = fora.nenhuma() ? null : proxima(abre.fim());
        while (aspa != null && aspa.inicio() < fim) {
            if (fora.encerra(aspa)) {
                return aspa.inicio();
            }
            aspa = proxima(aspa.fim());
        }
        return fim;
    }
}
