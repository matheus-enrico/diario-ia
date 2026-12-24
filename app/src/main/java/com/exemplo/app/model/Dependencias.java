package com.exemplo.app.model;

import com.exemplo.app.model.TextoMontado.Fonte;
import com.exemplo.app.model.TextoMontado.Recorte;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * As dependências escritas num pedaço de {@code pom.xml} ou {@code build.gradle}, pelo nome e sem a versão. Lê o texto uma vez só, da
 * esquerda para a direita, e só reconhece o que está escrito por inteiro.
 */
public final class Dependencias {

    private static final Set<String> ARQUIVOS = Set.of("pom.xml", "build.gradle", "build.gradle.kts");
    private static final int MAIS = 1_000;
    private static final int MAIOR_NOME = 300;

    private static final Pattern MARCA_XML = Pattern.compile("<!--|-->|<(/?)(dependency|exclusions?+|groupId|artifactId)\\s*+>");

    /** Só no começo de uma linha ou de um bloco: o que vem depois de "//" não vale. */
    private static final Pattern CONFIGURACAO = Pattern.compile("(?:^|[{;])[ \\t]*+(?:\"?+[A-Za-z]{0,60}?"
            + "(?:[iI]mplementation|[aA]pi|[cC]ompileOnly|[cC]ompileOnlyApi|[rR]untimeOnly|[aA]nnotationProcessor|[dD]evelopmentOnly"
            + "|[cC]ompile|[rR]untime|classpath|kapt|ksp)(?![A-Za-z])\"?+)[ \\t]*+(?:\\([\\s(]*+)?+(?=[\\w\"'])", Pattern.MULTILINE);
    private static final Pattern COMENTARIO = Pattern.compile("^[ \\t]*+/\\*", Pattern.MULTILINE);
    private static final Pattern COORDENADA = Pattern.compile("(?:(?:enforcedPlatform|platform|testFixtures)\\s*+\\(\\s*+)?+"
            + "[\"']([\\w.${}-]{1,150}+:[\\w.${}-]{1,150}+)(?::[^\"'\\n]*+)?+[\"']");
    private static final Pattern POR_CAMPO = Pattern.compile("group\\s*+[:=]\\s*+[\"']([^\"'\\n]{1,150}+)[\"']\\s*+,\\s*+"
            + "name\\s*+[:=]\\s*+[\"']([^\"'\\n]{1,150}+)[\"']");
    private static final Pattern CATALOGO = Pattern.compile("(?:(?:enforcedPlatform|platform)\\s*+\\(\\s*+)?+(libs(?:\\.\\w{1,100}+){1,10}+)");
    private static final Pattern DO_KOTLIN = Pattern.compile("(kotlin)\\s*+\\(\\s*+\"([\\w-]{1,100}+)\"");

    private final String texto;
    private final Map<String, TextoMontado> achadas = new LinkedHashMap<>();

    private Dependencias(String texto) {
        this.texto = texto;
    }

    /** Se o arquivo é um dos que dizem de que bibliotecas um projeto precisa. */
    public static boolean moramEm(String caminho) {
        return ARQUIVOS.contains(nome(caminho));
    }

    /** As que estão no texto novo e não no antigo. */
    static List<TextoMontado> acrescentadas(String caminho, Mudanca mudanca) {
        boolean xml = nome(caminho).endsWith(".xml");
        Map<String, TextoMontado> novas = de(mudanca.depois(), xml, false);
        novas.keySet().removeAll(de(mudanca.antes(), xml, true).keySet());
        return novas.values().stream().limit(MAIS).toList();
    }

    private static String nome(String caminho) {
        return caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    private static Map<String, TextoMontado> de(TextoCru texto, boolean xml, boolean antigo) {
        Dependencias dependencias = new Dependencias(texto.valor());
        if (xml) {
            dependencias.doMaven(antigo);
        } else {
            dependencias.doGradle();
        }
        return dependencias.achadas;
    }

    /** @param antigo se é o texto que saiu: nele, na dúvida, tudo já era dependência, e assim nenhuma parece nova à toa */
    private void doMaven(boolean antigo) {
        Matcher marca = MARCA_XML.matcher(texto);
        boolean comentario = false;
        // Uma edição pode começar no meio de uma dependência, e só se sabe disso quando ela fecha.
        boolean dentro = true;
        boolean abriu = false;
        boolean exclusoes = false;
        Faixa grupo = null;
        Faixa artefato = null;
        while (marca.find()) {
            String nome = marca.group(2);
            if (nome == null || comentario) {
                comentario = nome == null ? marca.group().equals("<!--") : comentario;
                continue;
            }
            boolean abre = marca.group(1).isEmpty();
            switch (nome) {
                case "dependency" -> {
                    if (dentro && (!abre || antigo)) {
                        guarda(grupo, artefato);
                    }
                    dentro = abre;
                    abriu = true;
                    exclusoes = false;
                    grupo = null;
                    artefato = null;
                }
                case "exclusion", "exclusions" -> exclusoes = abre;
                case "groupId" -> grupo = abre && dentro && !exclusoes ? conteudo(marca.end()) : grupo;
                default -> artefato = abre && dentro && !exclusoes ? conteudo(marca.end()) : artefato;
            }
        }
        // Ou acabar no meio de outra: o resto dela já estava no arquivo.
        if (dentro && (abriu || antigo)) {
            guarda(grupo, artefato);
        }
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

    private void doGradle() {
        Matcher configuracao = CONFIGURACAO.matcher(texto);
        Matcher comentario = COMENTARIO.matcher(texto);
        int i = 0;
        int proximoComentario = comentario.find() ? comentario.start() : texto.length();
        while (configuracao.find(i)) {
            if (configuracao.start() >= proximoComentario) {
                int fecha = texto.indexOf("*/", comentario.end());
                i = fecha < 0 ? texto.length() : fecha + 2;
                proximoComentario = comentario.find(i) ? comentario.start() : texto.length();
            } else {
                i = configuracao.end();
                umaDoGradle(i);
            }
        }
    }

    private void umaDoGradle(int inicio) {
        for (Pattern forma : List.of(COORDENADA, POR_CAMPO, CATALOGO, DO_KOTLIN)) {
            Matcher dependencia = forma.matcher(texto).region(inicio, texto.length());
            if (dependencia.lookingAt()) {
                Faixa primeira = new Faixa(dependencia.start(1), dependencia.end(1));
                if (dependencia.groupCount() == 1) {
                    guarda(null, primeira);
                } else {
                    guarda(primeira, new Faixa(dependencia.start(2), dependencia.end(2)));
                }
                return;
            }
        }
    }

    private void guarda(Faixa grupo, Faixa artefato) {
        if (artefato == null || artefato.vazia() || artefato.fim() - artefato.inicio() > MAIOR_NOME) {
            return;
        }
        List<Recorte> recortes = new ArrayList<>();
        String nome = texto.substring(artefato.inicio(), artefato.fim());
        if (grupo != null && !grupo.vazia() && grupo.fim() - grupo.inicio() <= MAIOR_NOME) {
            nome = texto.substring(grupo.inicio(), grupo.fim()) + ":" + nome;
            recortes.add(new Recorte(Fonte.ACAO, grupo));
            recortes.add(new Recorte(Fonte.SINAL, TextoMontado.DOIS_PONTOS));
        }
        recortes.add(new Recorte(Fonte.ACAO, artefato));
        achadas.putIfAbsent(nome, new TextoMontado(new TextoCru(nome), recortes));
    }
}
