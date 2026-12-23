package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acha a senha em endereços como o de um banco: vem depois do nome da pessoa e vai até a última arroba. O que parece porta
 * também pode ser o começo da senha, e por isso não é exceção.
 */
final class SenhasEmEnderecos {

    /** Com uma barra só também: é como o endereço fica quando chega no lugar de um caminho de arquivo. */
    private static final Pattern PESSOA = Pattern.compile(":/{1,2}+[^\\s/:?#\"'`<>]*+:");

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
            if (ultimaArroba > i) {
                marcas.marca(new Faixa(i, ultimaArroba));
                // Pode haver outra arroba no caminho, depois do servidor: a senha que se repete é só a parte antes da primeira.
                marcas.guardaSeComprido(new Faixa(i, letras.texto().indexOf('@', i)));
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
            Aspa aspa = letras.aspa(i);
            i = aspa == null ? i + Math.max(1, letras.barras(i)) : aspa.fim();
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
}
