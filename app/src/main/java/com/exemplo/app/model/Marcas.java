package com.exemplo.app.model;

import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * As letras de um texto que são segredo. Marca posições, e não valores: em "--password ana /home/ana", só o primeiro "ana"
 * é segredo.
 */
final class Marcas {

    static final String OCULTO = "[OCULTO]";
    private static final Pattern ITEM = Pattern.compile("[^\\s,;&|\"'`\\[\\](){}]++");
    private static final List<Pattern> COMECOS = Stream.of("[^\\s]", "(?!&[\\w.%-]{1,40}+=)[^\\s]", "[^\\s&]", "[^\\s&;]",
            "[^\\s&;,\"'`)}\\]]")
            .map(letra -> Pattern.compile("(?:(?:bearer|basic)\\s++)?+((?:" + letra + ")++)", Pattern.CASE_INSENSITIVE)).toList();
    private static final Pattern LINHA_DE_CHAVE = Pattern.compile("(?:\\\\[nr]|\\s)([\\w+/=-]++)");
    private static final int MAIOR_COMECO = 10_000;
    private static final int COMPRIDO = 8;
    private static final int MAIS_VALORES = 50;

    private final String texto;
    private final BitSet secretas = new BitSet();
    private final Set<String> compridos = new LinkedHashSet<>();

    Marcas(String texto) {
        this.texto = texto;
    }

    void marca(Faixa valor) {
        if (valor.vazia()) {
            return;
        }
        secretas.set(valor.inicio(), valor.fim());
        if ("[({".indexOf(texto.charAt(valor.inicio())) >= 0) {
            guardaItens(valor);
        } else {
            guardaSeComprido(valor);
            guardaComeco(valor);
        }
    }

    /**
     * Às vezes se esconde mais do que o segredo, como em "x&nome=ana": o que pode se repetir é só o "x". Como a senha também
     * pode ter um "&" ou uma ",", cada jeito de cortar vale.
     */
    void guardaComeco(Faixa valor) {
        for (Pattern comeco : COMECOS) {
            Matcher item = comeco.matcher(texto).region(valor.inicio(), Math.min(valor.fim(), valor.inicio() + MAIOR_COMECO));
            if (item.lookingAt()) {
                guardaSeComprido(new Faixa(item.start(1), item.end(1)));
            }
        }
    }

    /** As linhas de uma chave são compridas e podem aparecer sem o começo e o fim dela. */
    void guardaLinhas(Faixa bloco) {
        Matcher linha = LINHA_DE_CHAVE.matcher(texto).region(bloco.inicio(), bloco.fim());
        while (compridos.size() < MAIS_VALORES && linha.find()) {
            guardaSeComprido(new Faixa(linha.start(1), linha.end(1)));
        }
    }

    /** Numa lista, o segredo que pode se repetir é cada item, e não ela inteira. Os que têm espaço, quem a lê já guardou. */
    private void guardaItens(Faixa lista) {
        Matcher item = ITEM.matcher(texto).region(lista.inicio(), lista.fim());
        while (compridos.size() < MAIS_VALORES && item.find()) {
            guardaSeComprido(new Faixa(item.start(), item.end()));
        }
    }

    /** Um valor comprido, com letra e número, dificilmente é outra coisa: é segredo onde quer que se repita. */
    void guardaSeComprido(Faixa valor) {
        int inicio = valor.inicio();
        int fim = valor.fim();
        while (inicio < fim && !Character.isLetterOrDigit(texto.charAt(inicio))) {
            inicio++;
        }
        while (fim > inicio && !Character.isLetterOrDigit(texto.charAt(fim - 1))) {
            fim--;
        }
        if (fim - inicio < COMPRIDO || compridos.size() == MAIS_VALORES) {
            return;
        }
        String miolo = texto.substring(inicio, fim);
        if (miolo.chars().anyMatch(Character::isLetter) && miolo.chars().anyMatch(Character::isDigit)) {
            compridos.add(miolo);
        }
    }

    void marcaRepeticoes() {
        compridos.forEach(this::marcaRepeticoes);
    }

    /** Busca que nunca volta atrás no texto (Knuth-Morris-Pratt): a comum trava com valor e texto quase iguais. */
    private void marcaRepeticoes(String valor) {
        int[] recuos = recuos(valor);
        int iguais = 0;
        int marcadoAte = 0;
        for (int i = 0; i < texto.length(); i++) {
            while (iguais > 0 && (iguais == valor.length() || texto.charAt(i) != valor.charAt(iguais))) {
                iguais = recuos[iguais - 1];
            }
            if (texto.charAt(i) == valor.charAt(iguais)) {
                iguais++;
            }
            if (iguais == valor.length()) {
                secretas.set(Math.max(marcadoAte, i + 1 - iguais), i + 1);
                marcadoAte = i + 1;
            }
        }
    }

    /** Para cada começo do valor, o tamanho do maior pedaço que é começo e fim dele. */
    private static int[] recuos(String valor) {
        int[] recuos = new int[valor.length()];
        int iguais = 0;
        for (int i = 1; i < valor.length(); i++) {
            while (iguais > 0 && valor.charAt(i) != valor.charAt(iguais)) {
                iguais = recuos[iguais - 1];
            }
            if (valor.charAt(i) == valor.charAt(iguais)) {
                iguais++;
            }
            recuos[i] = iguais;
        }
        return recuos;
    }

    /** As de uma segunda leitura do mesmo texto: o que uma das duas esconde fica escondido. */
    void junta(Marcas outras) {
        secretas.or(outras.secretas);
    }

    String aplica() {
        if (secretas.isEmpty()) {
            return texto;
        }
        StringBuilder limpo = new StringBuilder();
        int copiado = 0;
        for (int inicio = secretas.nextSetBit(0); inicio >= 0; inicio = secretas.nextSetBit(copiado)) {
            limpo.append(texto, copiado, inicio).append(OCULTO);
            copiado = secretas.nextClearBit(inicio);
        }
        return limpo.append(texto, copiado, texto.length()).toString();
    }
}
