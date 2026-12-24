package com.exemplo.app.service.comando;

import com.exemplo.app.model.TextoMontado.Fonte;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O que o terminal entrega ao programa no lugar de uma palavra: sem as aspas, com {@code ~}, {@code $HOME} e {@code $PWD}
 * resolvidos. O que não dá para saber fica como foi escrito, e a palavra diz até onde é incerta.
 */
final class Expansao {

    private static final Pattern VARIAVEL = Pattern.compile("\\$(?:([A-Za-z_]\\w*+|[0-9@*#?!$-])|\\{([A-Za-z_]\\w*+)}|(\\(pwd\\)))");
    private static final Pattern LISTA = Pattern.compile("\\{[^{}]*+}");
    private static final String ESCAPADAS_ENTRE_ASPAS = "$`\"\\";

    private final Palavra palavra;
    private final String escrito;
    private final Pastas pastas;
    private final List<Letras> pedacos = new ArrayList<>();
    private int tamanho;
    private int incertoAte;
    private boolean entreAspas;
    private int i;

    /** @param incertoAte as letras antes desta posição podem ser outras */
    record Valor(Letras letras, int incertoAte) {

        String texto() {
            return letras.texto();
        }

        boolean certo() {
            return incertoAte == 0;
        }

        /** O nome depois da última barra não depende do que é incerto. */
        boolean nomeCerto() {
            return incertoAte <= texto().lastIndexOf('/') + 1;
        }
    }

    private Expansao(Palavra palavra, Pastas pastas) {
        this.palavra = palavra;
        this.escrito = palavra.texto();
        this.pastas = pastas;
    }

    static Valor de(Palavra palavra, Pastas pastas) {
        if (palavra.texto().length() > Letras.MAIOR) {
            return new Valor(Letras.vazias(), 1);
        }
        Expansao expansao = new Expansao(palavra, pastas);
        expansao.til();
        while (expansao.i < palavra.texto().length()) {
            expansao.passo(palavra.texto().charAt(expansao.i));
        }
        return new Valor(Letras.junta(expansao.pedacos), expansao.incertoAte);
    }

    /**
     * O que não é opção nem valor de uma. Depois de "--", nada mais é opção.
     *
     * @param comValor as opções que levam um valor na palavra seguinte
     */
    static List<Valor> semOpcoes(List<Valor> valores, Set<String> comValor) {
        List<Valor> restantes = new ArrayList<>();
        boolean acabaram = false;
        for (int i = 0; i < valores.size(); i++) {
            String texto = valores.get(i).texto();
            if (acabaram || !texto.startsWith("-")) {
                restantes.add(valores.get(i));
            } else {
                acabaram = "--".equals(texto);
                i += comValor.contains(texto) ? 1 : 0;
            }
        }
        return restantes;
    }

    /** Só no começo da palavra. {@code ~ana} é a pasta de outra pessoa, que não dá para saber. */
    private void til() {
        if (escrito.startsWith("~")) {
            int barra = escrito.indexOf('/');
            int fim = barra < 0 ? escrito.length() : barra;
            valor(fim, fim == 1 ? pastas.casa() : null);
        }
    }

    private void passo(char letra) {
        switch (letra) {
            case '\'' -> simples();
            case '"' -> {
                entreAspas = !entreAspas;
                i++;
            }
            case '\\' -> barra();
            case '$' -> cifrao();
            case '`' -> valor(Grupo.fim(escrito, i, new Heredocs(escrito)), null);
            case '(', '{' -> {
                if (entreAspas) {
                    copia(i + 1);
                } else {
                    grupo(letra);
                }
            }
            default -> copia(i + 1);
        }
    }

    private void simples() {
        if (entreAspas) {
            copia(i + 1);
            return;
        }
        int fecha = escrito.indexOf('\'', i + 1);
        i++;
        copia(fecha < 0 ? escrito.length() : fecha);
        i++;
    }

    private void barra() {
        if (entreAspas && i + 1 < escrito.length() && ESCAPADAS_ENTRE_ASPAS.indexOf(escrito.charAt(i + 1)) < 0) {
            copia(i + 2);
        } else {
            i++;
            copia(Math.min(i + 1, escrito.length()));
        }
    }

    private void cifrao() {
        Matcher variavel = VARIAVEL.matcher(escrito).region(i, escrito.length());
        if (variavel.lookingAt()) {
            valor(variavel.end(), sabida(variavel));
        } else if (escrito.startsWith("${", i)) {
            int fecha = escrito.indexOf('}', i);
            valor(fecha < 0 ? escrito.length() : fecha + 1, null);
        } else if (escrito.startsWith("$(", i) || escrito.startsWith("$'", i) && !entreAspas) {
            valor(Grupo.fim(escrito, i + 1, new Heredocs(escrito)), null);
        } else {
            copia(i + 1);
        }
    }

    /** Nula se não dá para saber. */
    private Letras sabida(Matcher variavel) {
        String nome = variavel.group(1) == null ? variavel.group(2) : variavel.group(1);
        if ("HOME".equals(nome)) {
            return pastas.casa();
        }
        // Sem nome, é o "$(pwd)".
        return nome == null || "PWD".equals(nome) ? pastas.atual() : null;
    }

    /** Uma lista entre chaves vira várias palavras: se uma delas pode mudar de pasta, não dá para saber quais são. */
    private void grupo(char abre) {
        Matcher lista = LISTA.matcher(escrito).region(i, escrito.length());
        if (abre == '(') {
            valor(Grupo.fim(escrito, i, new Heredocs(escrito)), null);
        } else if (lista.lookingAt() && (lista.group().contains("..") || lista.group().contains(",") && lista.group().contains("/"))) {
            valor(lista.end(), null);
        } else {
            copia(i + 1);
        }
    }

    /** O que vai daqui até ali vale isto. Nulo é não saber: fica o que foi escrito. */
    private void valor(int fim, Letras sabido) {
        if (sabido == null) {
            copia(fim);
            incertoAte = tamanho;
        } else {
            junta(sabido);
            i = fim;
        }
    }

    private void copia(int fim) {
        junta(Letras.de(Fonte.ACAO, escrito.substring(i, fim), palavra.inicio() + i));
        i = fim;
    }

    private void junta(Letras letras) {
        pedacos.add(letras);
        tamanho += letras.texto().length();
    }
}
