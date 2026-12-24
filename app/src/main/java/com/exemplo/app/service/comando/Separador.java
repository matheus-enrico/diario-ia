package com.exemplo.app.service.comando;

import java.util.ArrayList;
import java.util.List;

/**
 * Separa um texto do terminal nos comandos dele. Vê cada letra uma vez, da esquerda para a direita, e nunca falha: o que não fecha
 * vai até o fim do texto. O que está entre aspas, em {@code $(...)} ou num heredoc fica dentro da palavra ou some.
 */
final class Separador {

    private static final String BRANCOS = " \t\r";
    private static final String SEPARADORES = "\n;|&)";

    private final String texto;
    private final Heredocs heredocs;
    private final Montagem montagem;
    private final List<Comando> comandos = new ArrayList<>();
    private int i;
    /** Os parênteses abertos desde o último comando. */
    private int abertos;
    /** Quantos comandos, do começo, têm o código de saída escondido pelo que veio depois. */
    private int escondidos;
    /** Os que terminaram em ";" ou quebra de linha: só ficam escondidos se vier outro comando. */
    private int terminados;

    private Separador(String texto) {
        this.texto = texto;
        this.heredocs = new Heredocs(texto);
        this.montagem = new Montagem(texto);
    }

    static Separador de(String texto) {
        Separador separador = new Separador(texto);
        while (separador.i < texto.length()) {
            separador.passo(texto.charAt(separador.i));
        }
        separador.fechaComando();
        return separador;
    }

    /** As palavras de cada comando, sem os redirecionamentos. */
    List<Comando> comandos() {
        return comandos;
    }

    /** Se o código de saída do texto inteiro pode não ser o deste comando. */
    boolean escondido(int comando) {
        return comando < escondidos;
    }

    private void passo(char letra) {
        if (BRANCOS.indexOf(letra) >= 0) {
            montagem.fechaPalavra(i++);
        } else if (SEPARADORES.indexOf(letra) >= 0) {
            separa(letra);
        } else if (letra == '<' || letra == '>') {
            redirecionamento();
        } else if (letra == '\\') {
            barra();
        } else if (letra == '#' && !montagem.noMeioDePalavra()) {
            i = Grupo.comentario(texto, i);
        } else {
            comum(letra);
        }
    }

    private void barra() {
        if (texto.startsWith("\n", i + 1) || texto.startsWith("\r\n", i + 1)) {
            montagem.fechaPalavra(i);
            i = texto.indexOf('\n', i) + 1;
        } else {
            montagem.letra(i);
            i += 2;
        }
    }

    private void comum(char letra) {
        if (letra == '(' && montagem.vazia() && !texto.startsWith("((", i)) {
            // Um parêntese no lugar do comando só junta comandos: o que está dentro também roda.
            abertos++;
            i++;
        } else if ("'\"`(".indexOf(letra) >= 0) {
            grupo(i);
        } else if (letra == '$' && i + 1 < texto.length() && "('\"".indexOf(texto.charAt(i + 1)) >= 0) {
            grupo(i + 1);
        } else {
            montagem.letra(i++);
        }
    }

    private void grupo(int abertura) {
        montagem.aspas(i);
        i = Grupo.fim(texto, abertura, heredocs);
    }

    private void redirecionamento() {
        montagem.descartaNumero(i);
        if (texto.startsWith("(", i + 1)) {
            grupo(i + 1);
            return;
        }
        montagem.fechaPalavra(i);
        if (texto.startsWith("<<", i) && !texto.startsWith("<<<", i)) {
            i = heredocs.anota(i + 2);
            return;
        }
        do {
            i++;
        } while (i < texto.length() && "<>&|".indexOf(texto.charAt(i)) >= 0);
        montagem.redireciona();
    }

    private void separa(char letra) {
        if (texto.startsWith("&>", i)) {
            montagem.fechaPalavra(i++);
            return;
        }
        fechaComando();
        switch (letra) {
            case '\n' -> {
                separados(Comando.Separacao.LINHA);
                i = heredocs.pula(i + 1);
            }
            case ';' -> {
                separados(Comando.Separacao.LINHA);
                i++;
            }
            case ')' -> {
                fechaParentese();
                i++;
            }
            default -> {
                separados(separacao(letra));
                i += texto.startsWith("&&", i) || texto.startsWith("||", i) || texto.startsWith("|&", i) ? 2 : 1;
            }
        }
    }

    private Comando.Separacao separacao(char letra) {
        if (texto.startsWith("&&", i)) {
            return Comando.Separacao.E;
        }
        if (texto.startsWith("||", i)) {
            return Comando.Separacao.OU;
        }
        return letra == '|' ? Comando.Separacao.BARRA_VERTICAL : Comando.Separacao.SEGUNDO_PLANO;
    }

    private void fechaComando() {
        List<Palavra> palavras = montagem.fechaComando(i);
        if (!palavras.isEmpty()) {
            escondidos = Math.max(escondidos, terminados);
            comandos.add(new Comando(palavras, abertos, Comando.Fim.NENHUM));
            abertos = 0;
        }
    }

    /** Só o primeiro separador depois de um comando conta: numa linha em branco, a quebra já não diz nada dele. */
    private void separados(Comando.Separacao separacao) {
        if (separacao == Comando.Separacao.LINHA) {
            terminados = comandos.size();
        } else if (separacao != Comando.Separacao.E) {
            escondidos = comandos.size();
        }
        if (!comandos.isEmpty()) {
            comandos.add(comandos.removeLast().seguidoDe(separacao));
        }
    }

    private void fechaParentese() {
        if (abertos > 0) {
            abertos--;
        } else if (!comandos.isEmpty()) {
            comandos.add(comandos.removeLast().fechado());
        }
    }
}
