package com.exemplo.app.model;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acha o que parece segredo, em cada forma da seção 4.3 do SPEC, e troca por [OCULTO]. Se o texto é difícil de ler ou não há
 * certeza de onde um segredo termina, o texto inteiro vira [OCULTO].
 *
 * <p>O texto vem de fora e pode ter sido feito para travar: todo padrão tem começo fixo e repetição que não volta atrás.
 */
final class Mascara {

    private static final int CHAVE_CURTA = 20;

    /**
     * Onde uma palavra começa. Em "\neyJ", "%3DeyJ" e "[1meyJ", a letra de antes é de um código escrito com letras, e em
     * "-peyJ", de uma opção.
     */
    private static final String SOZINHO = "(?:(?<![A-Za-z0-9])|(?<=\\\\[nrt]|%[0-9A-Fa-f]{2}|\\\\x[0-9A-Fa-f]{2}|\\\\u[0-9A-Fa-f]{4}"
            + "|\\[[0-9;]{1,9}m|(?<![\\w-])-[A-Za-z]))";
    // Em cada padrão, a primeira letra vem antes, sozinha, porque recusa quase todo o texto de uma vez.
    private static final Pattern CHAVE_CONHECIDA = Pattern.compile("(?=[gxA])" + SOZINHO + "(?:gh[oprsu]_[A-Za-z0-9_]++|github_pat_\\w++"
            + "|glpat-[\\w-]++|xox[bp]-[\\w-]++|AKIA[0-9A-Z]{4,}+|AIza[\\w-]{4,}+)");
    private static final List<String> COMECOS_DE_CHAVE = List.of("gh", "github_pat_", "glpat-", "xox", "AKIA", "AIza", "sk-", "npm_");
    private static final Pattern TALVEZ_CHAVE = Pattern.compile(
            "(?=[sn])" + SOZINHO + "(?:(?<sk>sk-[\\w-]{6,}+)|(?<npm>npm_[A-Za-z0-9]{6,}+)\\w*+)");
    private static final Pattern JWT = Pattern.compile("(?=e)" + SOZINHO + "eyJ[\\w-]*+(?<resto>\\.[\\w-]++\\.[\\w-]*+)?+");
    private static final Pattern COMECO_DO_BLOCO = Pattern.compile("-----BEGIN ([A-Z0-9 ]{0,60}+)-----");
    private static final Pattern FIM_DO_BLOCO = Pattern.compile("-----END [A-Z0-9 ]{0,60}?PRIVATE KEY[A-Z0-9 ]{0,20}+-----");

    private final String texto;
    private final Marcas marcas;

    private Mascara(String texto) {
        this.texto = texto;
        this.marcas = new Marcas(texto);
    }

    static String esconde(String texto, boolean caminho) {
        return esconde(texto, caminho, List.of(new Faixa(0, texto.length()))).getFirst();
    }

    /** Só estes pedaços do texto, com as letras que o texto inteiro esconderia. */
    static List<String> esconde(String texto, boolean caminho, List<Faixa> pedacos) {
        Mascara mascara = new Mascara(texto);
        new Nomes(texto, caminho).marca(mascara.marcas);
        // Procurar um texto fixo é muito mais rápido do que tentar um padrão em cada letra, e quase nenhum texto tem estes.
        if (texto.contains("@") && (texto.contains(":/") || texto.contains(":\\"))) {
            new SenhasEmEnderecos(texto).marca(mascara.marcas);
        }
        if (texto.contains("-")) {
            new SenhasDoCurl(texto, caminho).marca(mascara.marcas);
        }
        if (COMECOS_DE_CHAVE.stream().anyMatch(texto::contains)) {
            mascara.marcaChaves();
        }
        if (texto.contains("eyJ")) {
            mascara.marcaJwt();
        }
        if (texto.contains("-----BEGIN ")) {
            mascara.marcaBlocos();
        }
        return mascara.marcas.aplica(pedacos);
    }

    private void marcaBlocos() {
        Matcher comeco = COMECO_DO_BLOCO.matcher(texto);
        Matcher fim = FIM_DO_BLOCO.matcher(texto);
        int i = 0;
        while (comeco.find(i)) {
            i = comeco.end();
            if (comeco.group(1).contains("PRIVATE KEY")) {
                i = fim.find(i) ? fim.end() : texto.length();
                marcas.marca(new Faixa(comeco.start(), i));
            }
        }
    }

    private void marcaChaves() {
        CHAVE_CONHECIDA.matcher(texto).results().forEach(chave -> marcas.marca(new Faixa(chave.start(), chave.end())));
        Matcher talvez = TALVEZ_CHAVE.matcher(texto);
        while (talvez.find()) {
            // "sk-" e "npm_" também começam nome comum: vale se for comprido ou tiver número.
            String chave = talvez.group("npm") == null ? talvez.group() : talvez.group("npm");
            if (chave.length() >= CHAVE_CURTA || chave.chars().anyMatch(Character::isDigit)) {
                marcas.marca(new Faixa(talvez.start(), talvez.end()));
            }
        }
    }

    /** Sem o resto depois do primeiro bloco, outro começo dentro dele também não o teria. */
    private void marcaJwt() {
        Matcher jwt = JWT.matcher(texto);
        while (jwt.find()) {
            if (jwt.group("resto") != null) {
                marcas.marca(new Faixa(jwt.start(), jwt.end()));
            }
        }
    }
}
