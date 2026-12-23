package com.exemplo.app.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Descobre onde fecha a lista que é o valor de um nome: {@code "tokens": ["x", null, "y"]} ou {@code TOKENS=("x" "y")}. */
final class Listas {

    /** Começa como lista mesmo que não feche: com aspas, outra lista, quebra de linha ou vírgula. */
    private static final Pattern LISTA = Pattern.compile(
            "[\\[(](?:\\s*+(?:\\\\*+[\"'`]|[\\[{(])|\\s*+\\n|[\\w.+-]{0,60}+\\s*+,\\s*+[\"'\\\\\\n])");
    private static final int MAIS_LISTAS_SEM_FIM = 20;
    private static final int COMPRIDA = 1_000;

    private final Letras letras;
    private final Palavras palavras;
    /** Os textos entre aspas da última lista lida. */
    private final List<Faixa> textos = new ArrayList<>();
    private int semFim;

    Listas(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
    }

    /**
     * A posição depois do que fecha a lista, ou -1 se ali não começa uma. Se não fechar, vale o primeiro da linha, e sem
     * nenhum, o fim do texto. Cada texto entre aspas dela é um segredo que pode se repetir.
     */
    int fim(int inicio, AspasAbertas fora, Marcas marcas) {
        int fim = fim(inicio, fora);
        textos.stream().filter(texto -> texto.fim() <= fim).forEach(marcas::guardaSeComprido);
        textos.clear();
        return fim;
    }

    private int fim(int inicio, AspasAbertas fora) {
        char abre = letras.letra(inicio);
        int tipo = "[({".indexOf(abre);
        if (tipo < 0) {
            return -1;
        }
        char fecha = "])}".charAt(tipo);
        // Cada lista sem fim é lida até o fim do texto: muitas assim só aparecem em texto feito para travar.
        if (semFim == MAIS_LISTAS_SEM_FIM) {
            return letras.tamanho();
        }
        int parada = fechamento(inicio, abre, fecha, fora);
        if (letras.letra(parada) == fecha) {
            return parada + 1;
        }
        semFim += parada - inicio > COMPRIDA ? 1 : 0;
        if (!letras.comeca(LISTA, inicio)) {
            return -1;
        }
        int naLinha = letras.texto().indexOf(fecha, inicio, Math.min(parada, letras.fimDaLinha(inicio)));
        return naLinha < 0 ? parada : naLinha + 1;
    }

    /** O que fecha a lista, ou onde a procura parou: no que fecha as aspas ou o comando de fora, ou no fim do texto. */
    private int fechamento(int inicio, char abre, char fecha, AspasAbertas fora) {
        int abertos = 0;
        int i = inicio;
        int anterior = -1;
        while (i < letras.tamanho() && i != anterior) {
            anterior = i;
            char letra = letras.letra(i);
            abertos += saldo(letra, abre, fecha);
            if (letra == '\\' || Aspa.aspas(letra)) {
                i = depoisDasAspas(i, fora);
            } else if (abertos > 0 && !fechaComando(letra, abre, fora)) {
                i++;
            }
        }
        return i;
    }

    private static int saldo(char letra, char abre, char fecha) {
        if (letra == abre) {
            return 1;
        }
        return letra == fecha ? -1 : 0;
    }

    private static boolean fechaComando(char letra, char abre, AspasAbertas fora) {
        return letra == ')' && abre != '(' && fora.noParentese();
    }

    /** Depois do texto entre aspas que começa ali. A mesma posição, se são as de fora que fecham. */
    private int depoisDasAspas(int i, AspasAbertas fora) {
        Aspa aspa = letras.aspa(i);
        if (aspa == null) {
            return i + letras.barras(i);
        }
        if (fora.encerra(aspa)) {
            return i;
        }
        Aspa fecha = fora.apostrofo(aspa) ? null : palavras.fechamento(aspa, fora);
        if (fecha == null) {
            return aspa.fim();
        }
        textos.add(new Faixa(aspa.fim(), fecha.inicio()));
        return fecha.fim();
    }
}
