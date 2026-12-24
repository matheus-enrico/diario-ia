package com.exemplo.app.model;

import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * As letras de um texto que são segredo. Marca posições, e não valores: em "--password ana /home/ana", só o primeiro "ana"
 * é segredo.
 */
final class Marcas {

    static final String OCULTO = "[OCULTO]";
    /** Uma palavra, ou uma barra com a quebra de linha que ela escreve: aceita as duas, e assim nunca recomeça. */
    private static final Pattern PALAVRA = Pattern.compile("\\\\[nr]?+|([^\\s\\\\]++)");
    private static final Pattern PEDACO = Pattern.compile("[^\\s\"'`,:{}\\\\]{8,}+");
    private static final int COMPRIDO = 8;
    private static final int MAIS_VALORES = 100;

    private final String texto;
    private final BitSet secretas = new BitSet();
    private final Set<String> compridos = new LinkedHashSet<>();
    private boolean tudo;

    Marcas(String texto) {
        this.texto = texto;
    }

    /** O texto inteiro vai sumir: não adianta procurar mais nada. */
    boolean tudo() {
        return tudo;
    }

    void marca(Faixa valor) {
        if (valor.equals(Faixa.TUDO)) {
            tudo = true;
        } else if (!valor.vazia()) {
            secretas.set(valor.inicio(), valor.fim());
            guardaSeComprido(valor);
            guardaPalavras(valor);
        }
    }

    /** O segredo pode se repetir só em parte: sem o "Bearer" de antes, ou uma linha de uma chave sem as outras. */
    private void guardaPalavras(Faixa valor) {
        Matcher palavra = PALAVRA.matcher(texto).region(valor.inicio(), valor.fim());
        while (!tudo && palavra.find()) {
            if (palavra.group(1) != null) {
                guardaSeComprido(new Faixa(palavra.start(1), palavra.end(1)));
            }
        }
    }

    /**
     * Um valor comprido, com letra e número, dificilmente é outra coisa: é segredo onde quer que se repita. Procurar cada um
     * custa uma volta pelo texto: com valores demais, some tudo.
     */
    void guardaSeComprido(Faixa valor) {
        int inicio = valor.inicio();
        int fim = valor.fim();
        while (inicio < fim && !Character.isLetterOrDigit(texto.charAt(inicio))) {
            inicio++;
        }
        while (fim > inicio && !Character.isLetterOrDigit(texto.charAt(fim - 1))) {
            fim--;
        }
        if (comprido(texto, inicio, fim)) {
            compridos.add(texto.substring(inicio, fim));
            tudo |= compridos.size() > MAIS_VALORES;
        }
    }

    private static boolean comprido(String texto, int inicio, int fim) {
        return fim - inicio >= COMPRIDO && texto.subSequence(inicio, fim).chars().anyMatch(Character::isLetter)
                && texto.subSequence(inicio, fim).chars().anyMatch(Character::isDigit);
    }

    static boolean temComprido(String texto, Faixa onde) {
        return PEDACO.matcher(texto).region(onde.inicio(), onde.fim()).results()
                .anyMatch(pedaco -> comprido(texto, pedaco.start(), pedaco.end()));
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

    /** Os pedaços do texto como se podem guardar. */
    List<String> aplica(List<Faixa> pedacos) {
        if (tudo || !secretas.isEmpty() && TextoDificil.dificil(texto)) {
            return pedacos.stream().map(pedaco -> OCULTO).toList();
        }
        compridos.forEach(this::marcaRepeticoes);
        return pedacos.stream().map(this::aplica).toList();
    }

    private String aplica(Faixa pedaco) {
        StringBuilder limpo = new StringBuilder();
        int copiado = pedaco.inicio();
        int inicio = secretas.nextSetBit(copiado);
        while (inicio >= 0 && inicio < pedaco.fim()) {
            limpo.append(texto, copiado, inicio).append(OCULTO);
            copiado = Math.min(secretas.nextClearBit(inicio), pedaco.fim());
            inicio = secretas.nextSetBit(copiado);
        }
        return limpo.append(texto, copiado, pedaco.fim()).toString();
    }
}
