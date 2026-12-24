package com.exemplo.app.model;

import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha as dependências num pedaço de {@code pom.xml}, que pode começar ou acabar no meio de uma. */
final class DependenciasDoPom {

    private static final Pattern MARCA = Pattern.compile("<!--|-->|<(/?)(dependency|exclusions?+|groupId|artifactId)\\s*+>");

    private final String texto;
    /** No texto que saiu, na dúvida, tudo já era dependência: assim nenhuma parece nova à toa. */
    private final boolean antigo;
    private final BiConsumer<Faixa, Faixa> aoAchar;
    /** O começo do texto pode ser o meio de uma dependência, e só se sabe disso quando ela fecha. */
    private boolean dentro = true;
    private boolean abriu;
    private boolean exclusoes;
    private Faixa grupo;
    private Faixa artefato;

    private DependenciasDoPom(String texto, boolean antigo, BiConsumer<Faixa, Faixa> aoAchar) {
        this.texto = texto;
        this.antigo = antigo;
        this.aoAchar = aoAchar;
    }

    /** @param aoAchar recebe onde estão o grupo e o artefato de cada uma, nulos se não estão escritos */
    static void acha(String texto, boolean antigo, BiConsumer<Faixa, Faixa> aoAchar) {
        DependenciasDoPom pom = new DependenciasDoPom(texto, antigo, aoAchar);
        Matcher marca = MARCA.matcher(texto);
        boolean comentario = false;
        while (marca.find()) {
            if (marca.group(2) == null) {
                comentario = "<!--".equals(marca.group());
            } else if (!comentario) {
                pom.marca(marca.group(2), marca.group(1).isEmpty(), marca.end());
            }
        }
        // O resto de uma que não fechou já estava no arquivo.
        pom.acaba(pom.abriu || antigo);
    }

    private void marca(String nome, boolean abre, int fim) {
        switch (nome) {
            case "dependency" -> {
                acaba(!abre || antigo);
                dentro = abre;
                abriu = true;
            }
            case "groupId" -> grupo = vale(abre) ? conteudo(fim) : grupo;
            case "artifactId" -> artefato = vale(abre) ? conteudo(fim) : artefato;
            default -> exclusoes = abre;
        }
    }

    private boolean vale(boolean abre) {
        return abre && dentro && !exclusoes;
    }

    private void acaba(boolean inteira) {
        if (dentro && inteira) {
            aoAchar.accept(grupo, artefato);
        }
        exclusoes = false;
        grupo = null;
        artefato = null;
    }

    /** O texto até a próxima marca, sem os espaços das pontas. */
    private Faixa conteudo(int inicio) {
        int fim = texto.indexOf('<', inicio);
        fim = fim < 0 ? inicio : fim;
        int comeco = inicio;
        while (comeco < fim && Character.isWhitespace(texto.charAt(comeco))) {
            comeco++;
        }
        while (fim > comeco && Character.isWhitespace(texto.charAt(fim - 1))) {
            fim--;
        }
        return new Faixa(comeco, fim);
    }
}
