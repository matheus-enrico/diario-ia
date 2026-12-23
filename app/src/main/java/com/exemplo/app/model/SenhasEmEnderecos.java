package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acha a senha em endereços como o de um banco: vem depois do nome da pessoa e vai até a última arroba. O que parece porta
 * também pode ser o começo da senha, e por isso não é exceção.
 */
final class SenhasEmEnderecos {

    /**
     * Com uma barra só também: é como o endereço fica quando chega no lugar de um caminho de arquivo. Em JSON, cada uma pode vir
     * escapada.
     */
    private static final Pattern PESSOA = Pattern.compile(":(?:\\\\*+/){1,2}+[^\\s/:?#\"'`<>]*+:");

    private final String texto;
    private final Aspas aspas;
    private int fimDoEndereco;
    private int ultimaArroba = -1;
    private int primeirasAspas;

    SenhasEmEnderecos(String texto) {
        this.texto = texto;
        this.aspas = new Aspas(texto);
    }

    void marca(Marcas marcas) {
        Matcher pessoa = PESSOA.matcher(texto);
        int i = 0;
        while (pessoa.find(i)) {
            i = pessoa.end();
            if (i >= fimDoEndereco) {
                percorre(i);
            }
            if (ultimaArroba > i) {
                marcas.marca(primeirasAspas < ultimaArroba ? Faixa.TUDO : new Faixa(i, ultimaArroba));
                // Pode haver outra arroba no caminho, depois do servidor: a senha que se repete é só a parte antes da primeira.
                marcas.guardaSeComprido(new Faixa(i, texto.indexOf('@', i)));
                i = ultimaArroba;
            }
        }
    }

    /** O endereço vai até um espaço ou até as aspas em volta dele. Outras aspas podem ser da senha. */
    private void percorre(int inicio) {
        int abriu = aspas.ate(inicio).abriu();
        ultimaArroba = -1;
        primeirasAspas = texto.length();
        int i = inicio;
        while (i < texto.length() && !termina(i, abriu)) {
            char letra = texto.charAt(i);
            ultimaArroba = letra == '@' ? i : ultimaArroba;
            primeirasAspas = letra == '\\' || Aspas.aspas(letra) ? Math.min(primeirasAspas, i) : primeirasAspas;
            i++;
        }
        fimDoEndereco = i;
    }

    private boolean termina(int i, int abriu) {
        char letra = texto.charAt(i);
        return Character.isWhitespace(letra)
                || (abriu < 0 ? letra == '<' || letra == '>' : letra == texto.charAt(abriu) && !continua(i + 1));
    }

    /** Em {@code 'abc'\''def'}, o terminal junta o que vem colado depois das aspas. */
    private boolean continua(int i) {
        return i < texto.length() && (Character.isLetterOrDigit(texto.charAt(i)) || "\\$\"'`".indexOf(texto.charAt(i)) >= 0);
    }
}
