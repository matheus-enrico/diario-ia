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
    /** Uma palavra de comando e mais alguma coisa: "rm -rf". Com um texto só, "ab;cd", é mais seguro esconder tudo. */
    private static final Pattern OUTRO_COMANDO = Pattern.compile("[&;|][a-z./_-]{1,60}+\\d?+[ \\t]++\\S");

    private final String texto;
    private final boolean caminho;

    Valor(String texto, boolean caminho) {
        this.texto = texto;
        this.caminho = caminho;
    }

    /** @param noTerminal se o valor está onde o terminal o leria, e um separador pode começar outro comando */
    Faixa le(int inicio, boolean noTerminal) {
        int barras = barras(inicio);
        char primeira = letra(inicio + barras);
        if (aspas(primeira)) {
            return entreAspas(inicio + barras + 1, primeira, barras, noTerminal);
        }
        if (primeira == '[' && aspas(letra(espacos(inicio + 1)))) {
            int fecha = texto.indexOf(']', inicio, limite(inicio));
            return new Faixa(inicio, fecha < 0 ? fimDaLinha(inicio) : fecha + 1);
        }
        if (primeira == '{' && !Character.isLetterOrDigit(letra(inicio + 1))) {
            return new Faixa(inicio, inicio);
        }
        return new Faixa(inicio, semAspas(inicio, inicio, noTerminal));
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

    private Faixa entreAspas(int inicio, char aspas, int barras, boolean noTerminal) {
        int fecha = fechamento(inicio, aspas, barras);
        if (fecha < 0) {
            return new Faixa(inicio, fimDaLinha(inicio));
        }
        int depois = fecha + barras(fecha) + 1;
        // O terminal junta o que vem grudado: "abc"def é um valor só.
        boolean continua = Character.isLetterOrDigit(letra(depois)) || aspas(letra(depois));
        return new Faixa(inicio, continua ? semAspas(inicio, depois, noTerminal) : fecha);
    }

    /**
     * A posição das aspas que fecham, contando as barras delas, ou -1. Aspas com mais barras do que as de abertura fazem
     * parte do valor.
     */
    private int fechamento(int inicio, char aspas, int barrasDaAbertura) {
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

    private int fimDaLinha(int inicio) {
        int fim = texto.indexOf('\n', inicio);
        return fim < 0 ? texto.length() : fim;
    }

    private int semAspas(int inicio, int aPartirDe, boolean noTerminal) {
        int fim = aPartirDe;
        while (!termina(fim, noTerminal)) {
            fim = Math.min(avanca(fim), texto.length());
        }
        while (fim > inicio && PONTUACAO.indexOf(letra(fim - 1)) >= 0) {
            fim--;
        }
        return fim;
    }

    private boolean termina(int i, boolean noTerminal) {
        char letra = letra(i);
        return Character.isWhitespace(letra) || caminho && letra == '/'
                || SEPARADORES.indexOf(letra) >= 0 && separa(i, noTerminal);
    }

    /** Um separador no meio de letras pode ser parte da senha: "ab;cd". */
    private boolean separa(int i, boolean noTerminal) {
        char seguinte = letra(i + 1);
        return Character.isWhitespace(seguinte) || seguinte == letra(i) || comeca(OUTRO_CAMPO, i)
                || noTerminal && comeca(OUTRO_COMANDO, i);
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
