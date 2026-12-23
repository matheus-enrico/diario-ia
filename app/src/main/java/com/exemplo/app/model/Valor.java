package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * Descobre onde termina o valor que começa numa posição do texto. É feito à mão, e não com uma expressão só, porque cada
 * letra é vista poucas vezes, qualquer que seja o texto.
 */
final class Valor {

    private static final int MAIOR = 10_000;
    private static final int MAIOR_TRECHO_ENTRE_ASPAS = 256;
    private static final String SEPARADORES = "&|;,";
    private static final String PONTUACAO = ".,;:)]}>\"'`\\";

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
    /** Um objeto não é o valor: os segredos de dentro têm nome próprio. Em "{!@#x", a chave faz parte da senha. */
    private static final Pattern OBJETO = Pattern.compile(
            "\\{(?:\\s|$|}(?![\\p{L}\\p{N}])|\\\\*+[\"'`][^\"'`\\n]{0,200}+[\"'`]\\s{0,20}+:)");

    private final String texto;
    private final boolean caminho;
    private final Listas listas;

    Valor(String texto, boolean caminho) {
        this.texto = texto;
        this.caminho = caminho;
        this.listas = new Listas(texto, this);
    }

    Faixa le(int inicio) {
        int barras = barras(inicio);
        char primeira = letra(inicio + barras);
        if (aspas(primeira)) {
            return entreAspas(inicio + barras + 1, primeira, barras);
        }
        if (comeca(OBJETO, inicio)) {
            return new Faixa(inicio, inicio);
        }
        int fimDaLista = listas.fim(inicio);
        if (fimDaLista < 0) {
            return new Faixa(inicio, semAspas(inicio, inicio));
        }
        // Depois da lista, letras grudadas ainda são do mesmo valor.
        boolean continua = Character.isLetterOrDigit(letra(fimDaLista));
        return new Faixa(inicio, continua ? semAspas(inicio, fimDaLista) : fimDaLista);
    }

    char letra(int posicao) {
        return posicao >= 0 && posicao < texto.length() ? texto.charAt(posicao) : '\n';
    }

    static boolean aspas(char letra) {
        return letra == '"' || letra == '\'' || letra == '`';
    }

    /** Pula espaços, sem passar da linha, e a quebra que o terminal ignora, com barra antes. */
    int espacos(int inicio) {
        int i = inicio;
        while (letra(i) == ' ' || letra(i) == '\t' || letra(i) == '\\' && letra(i + 1) == '\n' && i + 1 < texto.length()) {
            i += letra(i) == '\\' ? 2 : 1;
        }
        return i;
    }

    int barras(int inicio) {
        int i = inicio;
        while (letra(i) == '\\') {
            i++;
        }
        return i - inicio;
    }

    private Faixa entreAspas(int inicio, char aspas, int barras) {
        int fecha = fechamento(inicio, aspas, barras);
        if (fecha < 0) {
            return new Faixa(inicio, fimDaLinha(inicio));
        }
        int depois = fecha + barras(fecha) + 1;
        // O terminal junta o que vem grudado: "abc"def é um valor só.
        int fim = continua(depois, barras) ? semAspas(inicio, depois) : fecha;
        return new Faixa(inicio, fim > depois ? fim : fecha);
    }

    private boolean continua(int i, int barrasDaAbertura) {
        char letra = letra(i);
        if (letra == '\\') {
            // 'a'\''b' é como o terminal põe aspas simples dentro de aspas simples.
            return barrasDaAbertura == 0 && aspas(letra(i + 1));
        }
        if (letra == '.' || letra == ':') {
            return Character.isLetterOrDigit(letra(i + 1));
        }
        return !Character.isWhitespace(letra) && (SEPARADORES + ")]}>").indexOf(letra) < 0;
    }

    /**
     * A posição das aspas que fecham, contando as barras delas, ou -1. Aspas com mais barras do que as de abertura fazem
     * parte do valor.
     */
    int fechamento(int inicio, char aspas, int barrasDaAbertura) {
        int limite = limite(inicio);
        int i = inicio;
        while (i < limite) {
            int barras = barras(i);
            if (letra(i + barras) == aspas) {
                boolean fecha = barrasDaAbertura == 0 ? barras % 2 == 0 : barras <= barrasDaAbertura;
                if (fecha) {
                    return barrasDaAbertura == 0 ? i + barras : i;
                }
            }
            i += barras + 1;
        }
        return -1;
    }

    private int limite(int inicio) {
        return Math.min(texto.length(), inicio + MAIOR);
    }

    int fimDaLinha(int inicio) {
        int fim = texto.indexOf('\n', inicio);
        return fim < 0 ? texto.length() : fim;
    }

    private int semAspas(int inicio, int aPartirDe) {
        int fim = aPartirDe;
        while (!termina(fim)) {
            fim = Math.min(avanca(fim), texto.length());
        }
        while (fim > inicio && PONTUACAO.indexOf(letra(fim - 1)) >= 0) {
            fim--;
        }
        return fim;
    }

    private boolean termina(int i) {
        char letra = letra(i);
        return Character.isWhitespace(letra) || caminho && letra == '/' || fechaTextoDeFora(i)
                || SEPARADORES.indexOf(letra) >= 0 && separa(i);
    }

    /** Em {@code echo "senha=x";ls}, as aspas abriram antes do valor, e o separador é do terminal. */
    private boolean fechaTextoDeFora(int i) {
        int aspas = letra(i) == '\\' ? i + 1 : i;
        return aspas(letra(aspas)) && letra(aspas + 1) != '\n' && SEPARADORES.indexOf(letra(aspas + 1)) >= 0;
    }

    /** Um separador no meio de letras pode ser parte da senha: "ab;cd". */
    private boolean separa(int i) {
        char seguinte = letra(i + 1);
        return Character.isWhitespace(seguinte) || seguinte == letra(i) || comeca(OUTRO_CAMPO, i)
                || comeca(OUTRO_COMANDO, i);
    }

    private boolean comeca(Pattern padrao, int i) {
        return padrao.matcher(texto).region(i, texto.length()).lookingAt();
    }

    private int avanca(int i) {
        if (letra(i) == '\\' && letra(i + 1) != '\n') {
            return i + 2;
        }
        return aspas(letra(i)) && abre(letra(i + 1)) ? depoisDoTrechoEntreAspas(i) : i + 1;
    }

    /** Se a letra depois das aspas mostra que elas abrem um trecho, e não que fecham um que começou antes do valor. */
    private static boolean abre(char seguinte) {
        return !Character.isWhitespace(seguinte) && !aspas(seguinte) && (PONTUACAO + SEPARADORES).indexOf(seguinte) < 0;
    }

    private int depoisDoTrechoEntreAspas(int abertura) {
        int limite = Math.min(texto.length(), abertura + MAIOR_TRECHO_ENTRE_ASPAS);
        int fecha = texto.indexOf(letra(abertura), abertura + 1, limite);
        return fecha < 0 || texto.substring(abertura, fecha).indexOf('\n') >= 0 ? abertura + 1 : fecha + 1;
    }
}
