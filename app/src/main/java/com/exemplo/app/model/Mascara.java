package com.exemplo.app.model;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acha o que parece segredo, em cada forma da seção 4.3 do SPEC, e troca por [OCULTO].
 *
 * <p>O texto vem de fora e pode ter sido feito para travar: todo padrão tem começo fixo e repetição que não volta atrás.
 */
final class Mascara {

    private static final int CHAVE_CURTA = 20;

    // Em cada padrão, a primeira letra vem antes, sozinha, porque recusa quase todo o texto de uma vez.
    private static final Pattern CHAVE_CONHECIDA = Pattern.compile("(?=[gxA])(?:gh[oprsu]_[A-Za-z0-9_]++|github_pat_\\w++"
            + "|glpat-[\\w-]++|xox[bp]-[\\w-]++|AKIA[0-9A-Z]{4,}+|AIza[\\w-]{4,}+)");
    private static final List<String> COMECOS_DE_CHAVE = List.of("gh", "github_pat_", "glpat-", "xox", "AKIA", "AIza", "sk-", "npm_");
    private static final Pattern TALVEZ_CHAVE = Pattern.compile(
            "(?=[sn])(?<![A-Za-z0-9])(?:(?<sk>sk-[\\w-]{6,}+)|(?<npm>npm_[A-Za-z0-9]{6,}+)\\w*+)");
    private static final Pattern COMECO_DO_JWT = Pattern.compile("(?=e)(?<![A-Za-z0-9])eyJ");
    private static final Pattern BLOCO_DO_JWT = Pattern.compile("[\\w-]++");
    private static final Pattern RESTO_DO_JWT = Pattern.compile("\\.[\\w-]++\\.[\\w-]*+");
    /** A quebra de linha escrita com letras, como num texto em JSON. */
    private static final Pattern QUEBRA_ESCRITA = Pattern.compile("(?<!\\\\)\\\\++(?:r\\\\++)?+n");
    private static final Pattern COMECO_DO_BLOCO = Pattern.compile("-----BEGIN ([A-Z0-9 ]{0,60}+)-----");
    private static final Pattern FIM_DO_BLOCO = Pattern.compile("-----END [A-Z0-9 ]{0,60}?PRIVATE KEY[A-Z0-9 ]{0,20}+-----");

    private final String texto;
    private final Letras letras;
    private final Marcas marcas;

    private Mascara(String texto) {
        this.texto = texto;
        this.letras = new Letras(texto);
        this.marcas = new Marcas(texto);
    }

    static String esconde(String texto, boolean caminho) {
        Marcas marcas = marcas(texto, caminho);
        if (texto.contains("\\n")) {
            // Em {"x": "senha:\n  - y"}, há linhas dentro do texto. Do mesmo tamanho, as posições continuam valendo.
            String emLinhas = QUEBRA_ESCRITA.matcher(texto).replaceAll(achada -> " ".repeat(achada.end() - achada.start() - 1) + "\n");
            marcas.junta(marcas(emLinhas, caminho));
        }
        return marcas.aplica();
    }

    private static Marcas marcas(String texto, boolean caminho) {
        Mascara mascara = new Mascara(texto);
        Palavras palavras = new Palavras(mascara.letras, caminho);
        new Nomes(mascara.letras, palavras).marca(mascara.marcas);
        // Procurar um texto fixo é muito mais rápido do que tentar um padrão em cada letra, e quase nenhum texto tem estes.
        if (texto.contains(":/") && texto.contains("@")) {
            new SenhasEmEnderecos(mascara.letras).marca(mascara.marcas);
        }
        if (texto.contains("-")) {
            new SenhasDoCurl(mascara.letras, palavras).marca(mascara.marcas);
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
        mascara.marcas.marcaRepeticoes();
        return mascara.marcas;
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
                marcas.guardaLinhas(new Faixa(comeco.end(), i));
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
        Matcher comeco = COMECO_DO_JWT.matcher(texto);
        int i = 0;
        while (comeco.find(i)) {
            i = letras.fim(BLOCO_DO_JWT, comeco.start());
            int fim = letras.fim(RESTO_DO_JWT, i);
            if (fim >= 0) {
                marcas.marca(new Faixa(comeco.start(), fim));
                i = fim;
            }
        }
    }
}
