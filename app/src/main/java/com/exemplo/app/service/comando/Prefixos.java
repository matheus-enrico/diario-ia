package com.exemplo.app.service.comando;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** O que vem antes do comando e não muda o que ele faz: "sudo", "env X=1", "X=1", "time" e as palavras do próprio terminal. */
final class Prefixos {

    private static final Pattern ATRIBUICAO = Pattern.compile("[A-Za-z_]\\w*+(?:\\[[^\\]]*+])?\\+?=");
    /** Cada um com as opções dele que levam um valor na palavra seguinte. */
    private static final Map<String, Set<String>> CONHECIDOS = Map.ofEntries(
            Map.entry("sudo", Set.of("-u", "-g", "-h", "-p", "-C", "-T", "-U", "-r", "-t", "-D", "-R")),
            Map.entry("env", Set.of("-u", "-C")), Map.entry("time", Set.of("-f", "-o")), Map.entry("nohup", Set.of()),
            Map.entry("nice", Set.of("-n")), Map.entry("timeout", Set.of("-k", "-s")), Map.entry("then", Set.of()),
            Map.entry("do", Set.of()), Map.entry("else", Set.of()), Map.entry("if", Set.of()), Map.entry("elif", Set.of()),
            Map.entry("while", Set.of()), Map.entry("until", Set.of()), Map.entry("{", Set.of()));

    private Prefixos() {
    }

    /** As palavras a partir do programa. Vazia se não houver nenhum. */
    static List<Palavra> tira(List<Palavra> palavras) {
        int i = 0;
        while (i < palavras.size()) {
            Palavra palavra = palavras.get(i);
            Set<String> comValor = palavra.entreAspas() ? null : CONHECIDOS.get(programa(palavra));
            if (ATRIBUICAO.matcher(palavra.texto()).lookingAt()) {
                i++;
            } else if (comValor == null) {
                return palavras.subList(i, palavras.size());
            } else {
                i = depoisDasOpcoes(palavras, i + 1, comValor) + ("timeout".equals(programa(palavra)) ? 1 : 0);
            }
        }
        return List.of();
    }

    private static int depoisDasOpcoes(List<Palavra> palavras, int primeira, Set<String> comValor) {
        int i = primeira;
        while (i < palavras.size() && palavras.get(i).opcao()) {
            i += comValor.contains(palavras.get(i).texto()) ? 2 : 1;
        }
        return i;
    }

    /** O nome do programa, sem a pasta dele nem a barra que evita um apelido, como em {@code \rm}. */
    static String programa(Palavra palavra) {
        String texto = palavra.texto();
        String nome = texto.substring(texto.lastIndexOf('/') + 1);
        return nome.startsWith("\\") ? nome.substring(1) : nome;
    }
}
