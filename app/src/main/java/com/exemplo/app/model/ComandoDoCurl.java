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

    /** Em "2>&1" e "&> a", o "&" não separa comandos. Colado dos dois lados, pode ser de um endereço sem aspas. */
    private static final Pattern SEPARADOR = Pattern.compile("[;\\n]|(?<!>)\\||&&|(?<=&)&|(?<=\\s)&(?!>)|(?<!>)&(?=\\s)");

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
            if (separa(letra)) {
                separador(letra);
            } else if (!pulaEscapada(letra)) {
                abreOuFecha(letra, emVolta());
            }
            posicao++;
        }
        return this;
    }

    /** O que está aberto mais perto dali, ou uma quebra de linha. */
    private char emVolta() {
        return abertos.isEmpty() ? '\n' : abertos.charAt(abertos.length() - 1);
    }

    private boolean entreAspas() {
        return emVolta() == '\'' || emVolta() == '"';
    }

    /** Entre aspas simples, a barra é uma letra comum. */
    private boolean pulaEscapada(char letra) {
        boolean simples = emVolta() == '\'';
        if (simples ? !texto.startsWith(ESCAPADA, posicao) : letra != '\\') {
            return false;
        }
        contaAspas(simples ? letra : letra(posicao + 1));
        posicao += simples ? ESCAPADA.length() - 1 : letra(posicao + 1) == '\r' ? 2 : 1;
        return true;
    }

    private void abreOuFecha(char letra, char emVolta) {
        if (letra == (emVolta == '(' ? ')' : emVolta) && !abertos.isEmpty()) {
            fecha();
        } else if (abre(letra, emVolta)) {
            apostrofo |= APOSTROFO.matcher(texto).region(posicao, texto.length()).useTransparentBounds(true).lookingAt();
            abertos.append(letra);
        } else {
            contaAspas(letra);
        }
    }

    /** Entre aspas duplas, o terminal só entende {@code $(} e a crase. Entre simples, nada. */
    private boolean abre(char letra, char emVolta) {
        return switch (emVolta) {
            case '\'' -> false;
            case '"' -> letra == '`' || letra == '(' && letra(posicao - 1) == '$';
            default -> letra == '(' || Aspas.aspas(letra);
        };
    }

    /** As que o terminal não abre ali, mas que podem ser de um comando dentro de outro. */
    private void contaAspas(char letra) {
        aspasDepoisDoCurl += Aspas.aspas(letra) && abertos.length() == nivel ? 1 : 0;
    }

    /** Fechar as aspas de {@code "curl"} não encerra o comando: em {@code ["curl", "-u", "x"]}, ele segue. */
    private void fecha() {
        boolean acaba = emVolta() == '(' && certo();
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
        return entreAspas() ? aspasSimples : tudoFecha && aspasDepoisDoCurl == 0;
    }

    private boolean separa(char letra) {
        return ";\n|&".indexOf(letra) >= 0
                && SEPARADOR.matcher(texto).region(posicao, texto.length()).useTransparentBounds(true).lookingAt();
    }

    private char letra(int i) {
        return i >= 0 && i < texto.length() ? texto.charAt(i) : '\n';
    }
}
