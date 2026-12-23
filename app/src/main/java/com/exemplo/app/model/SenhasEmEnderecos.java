package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha a senha em endereços como o de um banco: vem depois do nome da pessoa e antes do servidor. */
final class SenhasEmEnderecos {

    /** Com uma barra só também: é como o endereço fica quando chega no lugar de um caminho de arquivo. */
    private static final Pattern PESSOA = Pattern.compile(":/{1,2}+([^\\s/:@?#\"'`<>]*+):");
    private static final Pattern SITE = Pattern.compile("(?<=(?:https?|wss?))");
    private static final Pattern PORTA = Pattern.compile("(?:80|443|[1-9]\\d{3,4}+)(?=[/?#])");
    private static final Pattern NOME_DE_SERVIDOR = Pattern.compile("localhost|.*\\..*");
    private static final Pattern OUTRO_SERVIDOR = Pattern.compile("[\\w-]++(?:\\.[\\w-]*[A-Za-z]|:\\d)");

    private final Letras letras;
    private final AspasAbertas abertas;
    private int fimDoEndereco;
    private int ultimaArroba = -1;

    SenhasEmEnderecos(Letras letras) {
        this.letras = letras;
        this.abertas = new AspasAbertas(letras);
    }

    void marca(Marcas marcas) {
        Matcher pessoa = PESSOA.matcher(letras.texto());
        int i = 0;
        while (pessoa.find(i)) {
            i = pessoa.end();
            if (i >= fimDoEndereco) {
                percorre(i);
            }
            if (ultimaArroba > i && !porta(pessoa)) {
                marcas.marca(new Faixa(i, ultimaArroba));
                i = ultimaArroba;
            }
        }
    }

    /** O endereço vai até um espaço ou até as aspas em volta dele. Outras aspas podem ser da senha. */
    private void percorre(int inicio) {
        abertas.ate(inicio);
        ultimaArroba = -1;
        int i = inicio;
        while (!termina(i)) {
            ultimaArroba = letras.letra(i) == '@' ? i : ultimaArroba;
            i += Math.max(1, letras.barras(i));
        }
        fimDoEndereco = i;
    }

    private boolean termina(int i) {
        char letra = letras.letra(i);
        if (letra == '\\' || Aspa.aspas(letra)) {
            Aspa aspa = letras.aspa(i);
            return aspa != null && abertas.encerra(aspa);
        }
        return Character.isWhitespace(letra) || abertas.nenhuma() && (letra == '<' || letra == '>');
    }

    /**
     * Em "servidor:8080/a@b" o que vem depois dos dois-pontos é a porta, e não uma senha. Só vale para um número que costuma
     * ser porta, e se o que vem antes parece mais um servidor do que o que vem depois da arroba.
     */
    private boolean porta(Matcher pessoa) {
        if (!letras.comeca(PORTA, pessoa.end())) {
            return false;
        }
        return NOME_DE_SERVIDOR.matcher(pessoa.group(1)).matches()
                || letras.comeca(SITE, pessoa.start()) && !letras.comeca(OUTRO_SERVIDOR, ultimaArroba + 1);
    }
}
