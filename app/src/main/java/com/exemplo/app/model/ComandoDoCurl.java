package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * Diz se um ponto do texto ainda está no comando do último curl: "&&", "||", ";", "|", "&" ou uma quebra de linha o encerra, se
 * não estiver entre aspas nem entre parênteses que abriram depois dele. Anda só para a frente e vê cada letra uma vez.
 */
final class ComandoDoCurl {

    /** Em "d'água" e "it's", a aspa é da palavra. Em {@code -d'x'}, é do terminal. */
    private static final Pattern APOSTROFO = Pattern.compile("(?<=(?<![\\p{L}\\p{N}_-])\\p{L}{1,20})'(?=\\p{L})");
    private static final int NENHUM = -1;
    /** Como se escreve no terminal uma aspa simples dentro de aspas simples. */
    private static final String ESCAPADA = "'\\''";

    private final String texto;
    private final boolean aspasSimples;
    private final boolean tudoFecha;
    /** As aspas e os parênteses abertos ali, do mais de fora ao mais de dentro. */
    private final StringBuilder abertos = new StringBuilder();
    private int posicao;
    private int nivel = NENHUM;
    private int aspasDepoisDoCurl;
    /** Houve uma quebra de linha, e ainda não se sabe com o que a linha de baixo começa. */
    private boolean quebrou;
    private boolean emOutraLinha;
    private boolean talvezOutro;
    private boolean apostrofo;

    ComandoDoCurl(String texto) {
        this(texto, new ComandoDoCurl(texto, false).ate(texto.length()).tudoFechou());
    }

    private ComandoDoCurl(String texto, boolean tudoFecha) {
        this.texto = texto;
        this.tudoFecha = tudoFecha;
        this.aspasSimples = tudoFecha && texto.indexOf('(') < 0 && !TextoDificil.aspasConfusas(texto);
    }

    private boolean tudoFechou() {
        return abertos.isEmpty() && !apostrofo;
    }

    /** Um "curl" dentro do que o outro recebe, como em {@code -d "usa curl; x"}, não encerra o outro. */
    void comeca(int inicio) {
        ate(inicio);
        if (acabou() || abertos.length() <= nivel) {
            nivel = abertos.length();
            aspasDepoisDoCurl = 0;
            quebrou = false;
            emOutraLinha = false;
            talvezOutro = false;
        }
    }

    boolean acabou() {
        return nivel == NENHUM || emOutraLinha && !quebrou;
    }

    /** Entre aspas com outras dentro não há certeza: pode ter acabado. */
    boolean talvezAcabou() {
        return talvezOutro;
    }

    ComandoDoCurl ate(int fim) {
        while (posicao < Math.min(fim, texto.length())) {
            char letra = texto.charAt(posicao);
            confereQuebra(letra);
            char dentroDe = abertos.isEmpty() ? '\n' : abertos.charAt(abertos.length() - 1);
            if (dentroDe == '\'' || dentroDe == '"') {
                entreAspas(letra, dentroDe);
            } else {
                solta(letra, dentroDe);
            }
            posicao++;
        }
        return this;
    }

    private void entreAspas(char letra, char aspas) {
        if (letra == '\\' && aspas == '"') {
            posicao++;
            contaAspas(letra(posicao));
        } else if (texto.startsWith(ESCAPADA, posicao) && aspas == '\'') {
            contaAspas(letra);
            posicao += ESCAPADA.length() - 1;
        } else if (letra == aspas) {
            fecha();
        } else if (aspas == '"' && (letra == '`' || letra == '(' && letra(posicao - 1) == '$')) {
            abertos.append(letra);
        } else if (Aspas.aspas(letra)) {
            contaAspas(letra);
        } else if (separa(letra)) {
            separador(letra);
        }
    }

    private void solta(char letra, char dentroDe) {
        if (letra == '\\') {
            posicao += letra(posicao + 1) == '\r' ? 2 : 1;
            contaAspas(letra(posicao));
        } else if (letra == '`' && dentroDe == '`' || letra == ')' && dentroDe == '(') {
            fecha();
        } else if (Aspas.aspas(letra) || letra == '(') {
            apostrofo |= letra == '\'' && APOSTROFO.matcher(texto).region(posicao, texto.length()).useTransparentBounds(true).lookingAt();
            abertos.append(letra);
        } else if (separa(letra)) {
            separador(letra);
        }
    }

    /** As que o terminal não abre ali, mas que podem ser de um comando dentro de outro. */
    private void contaAspas(char letra) {
        aspasDepoisDoCurl += Aspas.aspas(letra) && abertos.length() == nivel ? 1 : 0;
    }

    /** Fechar as aspas de {@code "curl"} não encerra o comando: em {@code ["curl", "-u", "x"]}, ele segue. */
    private void fecha() {
        boolean acaba = abertos.charAt(abertos.length() - 1) == '(' && certo();
        abertos.setLength(abertos.length() - 1);
        if (abertos.length() < nivel) {
            nivel = acaba ? NENHUM : abertos.length();
            aspasDepoisDoCurl = 0;
        }
    }

    private void separador(char letra) {
        if (abertos.length() == nivel) {
            quebrou |= letra == '\n';
            if (letra != '\n' && certo()) {
                nivel = NENHUM;
            } else if (letra != '\n') {
                talvezAcabe();
            }
        }
    }

    /**
     * Nenhum comando começa com um traço ou, numa lista, com aspas: a linha de baixo ainda é do curl, mesmo que a do meio não
     * parecesse.
     */
    private void confereQuebra(char letra) {
        if (quebrou && !Character.isWhitespace(letra)) {
            quebrou = false;
            boolean outra = letra != '-' && !Aspas.aspas(letra);
            emOutraLinha = outra && certo();
            if (outra) {
                talvezAcabe();
            }
        }
    }

    private void talvezAcabe() {
        talvezOutro |= aspasDepoisDoCurl % 2 == 0;
    }

    /** Se dá para confiar no que está aberto ali. Dentro de aspas, só se não houver outras no texto, nem parênteses. */
    private boolean certo() {
        boolean entreAspas = !abertos.isEmpty() && "\"'".indexOf(abertos.charAt(abertos.length() - 1)) >= 0;
        return entreAspas ? aspasSimples : tudoFecha && aspasDepoisDoCurl == 0;
    }

    /** Em "2>&1" e "&> a", o "&" não separa comandos. Colado dos dois lados, pode ser de um endereço sem aspas. */
    private boolean separa(char letra) {
        char antes = letra(posicao - 1);
        char depois = letra(posicao + 1);
        boolean solto = Character.isWhitespace(antes) || Character.isWhitespace(depois);
        return switch (letra) {
            case ';', '\n' -> true;
            case '|' -> antes != '>';
            case '&' -> antes == '&' || depois == '&' || solto && antes != '>' && depois != '>';
            default -> false;
        };
    }

    private char letra(int i) {
        return i >= 0 && i < texto.length() ? texto.charAt(i) : '\n';
    }
}
