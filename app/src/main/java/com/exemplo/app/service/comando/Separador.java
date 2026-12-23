package com.exemplo.app.service.comando;

import java.util.ArrayList;
import java.util.List;

/**
 * Separa um texto do terminal nos comandos dele. Vê cada letra uma vez, da esquerda para a direita, e nunca falha: o que não fecha
 * vai até o fim do texto. O que está entre aspas, em {@code $(...)} ou num heredoc fica dentro da palavra ou some.
 */
final class Separador {

    private static final int NENHUMA = -1;

    private final String texto;
    private final Heredocs heredocs;
    private final List<Comando> comandos = new ArrayList<>();
    private List<Palavra> palavras = new ArrayList<>();
    private int i;
    private int comeco = NENHUMA;
    private boolean entreAspas;
    /** A próxima palavra é para onde vai a saída, ou de onde vem a entrada. */
    private boolean redireciona;
    /** Quantos comandos, do começo, têm o código de saída escondido pelo que veio depois. */
    private int escondidos;
    /** Os que terminaram em ";" ou quebra de linha: só ficam escondidos se vier outro comando. */
    private int terminados;

    private Separador(String texto) {
        this.texto = texto;
        this.heredocs = new Heredocs(texto);
    }

    static Separador de(String texto) {
        Separador separador = new Separador(texto);
        while (separador.i < texto.length()) {
            separador.passo(texto.charAt(separador.i));
        }
        separador.fechaComando();
        return separador;
    }

    List<Comando> comandos() {
        return comandos;
    }

    /** Se o código de saída do texto inteiro pode não ser o deste comando. */
    boolean escondido(int comando) {
        return comando < escondidos;
    }

    private void passo(char letra) {
        switch (letra) {
            case ' ', '\t', '\r', ')' -> branco(letra);
            case '\\' -> barra();
            case '\'', '"', '`', '$', '(' -> grupo(letra);
            case '#' -> i = comeco == NENHUMA ? Grupo.comentario(texto, i) : i + 1;
            case '<', '>' -> redirecionamento(letra);
            case '\n', ';', '|', '&' -> separa(letra);
            default -> letra(1);
        }
    }

    private void branco(char letra) {
        if (letra == ')') {
            fechaComando();
        } else {
            fechaPalavra();
        }
        i++;
    }

    private void letra(int tamanho) {
        comeco = comeco == NENHUMA ? i : comeco;
        i += tamanho;
    }

    private void barra() {
        if (texto.startsWith("\n", i + 1) || texto.startsWith("\r\n", i + 1)) {
            fechaPalavra();
            i = texto.indexOf('\n', i) + 1;
        } else {
            letra(2);
        }
    }

    private void grupo(char letra) {
        boolean cifrao = letra == '$';
        if (cifrao && (i + 1 == texto.length() || "('\"".indexOf(texto.charAt(i + 1)) < 0)) {
            letra(1);
        } else if (letra == '(' && comeco == NENHUMA && palavras.isEmpty() && !texto.startsWith("((", i)) {
            // Um parêntese no lugar do comando só junta comandos: o que está dentro também roda.
            i++;
        } else {
            letra(cifrao ? 1 : 0);
            entreAspas = true;
            i = Grupo.fim(texto, i, heredocs);
        }
    }

    private void redirecionamento(char sinal) {
        // O número colado no sinal, como em "2>", diz qual saída, e não é uma palavra.
        if (comeco != NENHUMA && texto.substring(comeco, i).chars().allMatch(Character::isDigit)) {
            comeco = NENHUMA;
        }
        if (texto.startsWith("(", i + 1)) {
            letra(1);
            entreAspas = true;
            i = Grupo.fim(texto, i, heredocs);
            return;
        }
        fechaPalavra();
        if (sinal == '<' && texto.startsWith("<<", i) && !texto.startsWith("<<<", i)) {
            i = heredocs.anota(i + 2);
            return;
        }
        do {
            i++;
        } while (i < texto.length() && "<>&|".indexOf(texto.charAt(i)) >= 0);
        redireciona = true;
    }

    private void separa(char letra) {
        if (letra == '&' && texto.startsWith(">", i + 1)) {
            fechaPalavra();
            i++;
            return;
        }
        fechaComando();
        boolean dobrado = texto.startsWith(letra == '|' && texto.startsWith("&", i + 1) ? "&" : String.valueOf(letra), i + 1);
        if (letra == ';' || letra == '\n') {
            terminados = comandos.size();
        } else if (letra == '|' || !dobrado) {
            escondidos = comandos.size();
        }
        i += dobrado && letra != '\n' ? 2 : 1;
        i = letra == '\n' ? heredocs.pula(i) : i;
    }

    private void fechaPalavra() {
        if (comeco != NENHUMA && redireciona) {
            redireciona = false;
        } else if (comeco != NENHUMA) {
            palavras.add(new Palavra(comeco, texto.substring(comeco, Math.min(i, texto.length())), entreAspas));
        }
        comeco = NENHUMA;
        entreAspas = false;
    }

    private void fechaComando() {
        fechaPalavra();
        redireciona = false;
        if (!palavras.isEmpty()) {
            escondidos = Math.max(escondidos, terminados);
            comandos.add(new Comando(palavras));
            palavras = new ArrayList<>();
        }
    }
}
