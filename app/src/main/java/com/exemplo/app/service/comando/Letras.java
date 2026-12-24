package com.exemplo.app.service.comando;

import com.exemplo.app.model.Faixa;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.TextoMontado;
import com.exemplo.app.model.TextoMontado.Fonte;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/** Um texto em que cada letra sabe de que posição de qual fonte veio. Nunca muda. */
final class Letras {

    /** O maior caminho que o Mac aceita. Maior do que isso não é caminho de verdade. */
    static final int MAIOR = 1024;
    private static final Letras VAZIAS = new Letras("", new int[0]);
    private static final Letras BARRA = de(Fonte.SINAL, "/", 0);
    private static final int FONTES = Fonte.values().length;

    private final String texto;
    /** A posição vezes o número de fontes, mais o número da fonte. */
    private final int[] origens;

    private Letras(String texto, int[] origens) {
        this.texto = texto;
        this.origens = origens;
    }

    /** @param inicio onde o pedaço começa na fonte */
    static Letras de(Fonte fonte, String pedaco, int inicio) {
        int[] origens = new int[pedaco.length()];
        for (int i = 0; i < origens.length; i++) {
            origens[i] = (inicio + i) * Fonte.values().length + fonte.ordinal();
        }
        return new Letras(pedaco, origens);
    }

    static Letras junta(List<Letras> pedacos) {
        int[] origens = new int[pedacos.stream().mapToInt(pedaco -> pedaco.origens.length).sum()];
        StringBuilder texto = new StringBuilder(origens.length);
        for (Letras pedaco : pedacos) {
            System.arraycopy(pedaco.origens, 0, origens, texto.length(), pedaco.origens.length);
            texto.append(pedaco.texto);
        }
        return new Letras(texto.toString(), origens);
    }

    String texto() {
        return texto;
    }

    Letras pedaco(int inicio, int fim) {
        return new Letras(texto.substring(inicio, fim), Arrays.copyOfRange(origens, inicio, fim));
    }

    /**
     * O caminho completo, sem "." nem "..".
     *
     * @param pasta de onde ele parte, já completa; nula se não dá para saber
     */
    Optional<Letras> caminho(Letras pasta) {
        if (!texto.startsWith("/")) {
            return pasta == null || texto.isEmpty() ? Optional.empty() : junta(List.of(pasta, BARRA, this)).caminho(null);
        }
        if (texto.length() > MAIOR) {
            return Optional.empty();
        }
        List<Letras> partes = new ArrayList<>();
        nomes().forEach(nome -> partes.addAll(List.of(BARRA, nome)));
        return Optional.of(partes.isEmpty() ? BARRA : junta(partes));
    }

    /** Os nomes entre as barras, com os "." e ".." já resolvidos. */
    private Deque<Letras> nomes() {
        Deque<Letras> nomes = new ArrayDeque<>();
        int inicio = 0;
        while (inicio <= texto.length()) {
            int barra = texto.indexOf('/', inicio);
            int fim = barra < 0 ? texto.length() : barra;
            switch (texto.substring(inicio, fim)) {
                case "", "." -> { }
                case ".." -> nomes.pollLast();
                default -> nomes.add(pedaco(inicio, fim));
            }
            inicio = fim + 1;
        }
        return nomes;
    }

    TextoMontado montado() {
        List<TextoMontado.Recorte> recortes = new ArrayList<>();
        int inicio = 0;
        for (int i = 1; i <= origens.length; i++) {
            if (i == origens.length || origens[i] != origens[i - 1] + FONTES) {
                int posicao = origens[inicio] / FONTES;
                recortes.add(new TextoMontado.Recorte(Fonte.values()[origens[inicio] % FONTES],
                        new Faixa(posicao, posicao + i - inicio)));
                inicio = i;
            }
        }
        return new TextoMontado(new TextoCru(texto), recortes);
    }

    static Letras vazias() {
        return VAZIAS;
    }
}
