package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acha o que parece segredo, em cada forma da seção 4.3 do SPEC, e troca por [OCULTO].
 *
 * <p>O texto vem de fora e pode ter sido feito para travar: todo padrão tem começo fixo e repetição que não volta atrás.
 */
final class Mascara {

    private static final int CHAVE_CURTA = 20;

    // A primeira letra vem antes, sozinha, porque recusa quase todo o texto sem tentar nome por nome.
    private static final Pattern NOME = Pattern.compile("(?=[aAcCpPsStT])(?:senha|password|passwd|pwd|secret|token|api[_-]?key"
            + "|(?:access|private)[_-]?key|credential)[\\p{L}\\p{N}_-]*+", Pattern.CASE_INSENSITIVE);
    private static final Pattern PONTO_NO_NOME = Pattern.compile("\\.[\\p{L}\\p{N}_.-]*+");
    private static final Pattern INDICE = Pattern.compile("\\[[\\p{L}\\p{N}_.-]{1,60}+]");
    /** "Token.java:12" ou "Token.java:[12,5]": o que vem depois dos dois-pontos é a linha do arquivo. */
    private static final Pattern LINHA_DE_ARQUIVO = Pattern.compile("(?<=\\.(?:java|kt|kts|groovy|scala|js|jsx|mjs|cjs|ts|tsx|vue|py|rb"
            + "|go|rs|php|cs|c|h|cc|cpp|hpp|swift|dart|html|css|scss|json|yml|yaml|xml|toml|properties|md|txt|sql|sh|log|csv)):"
            + "\\[?+\\d{1,6}+(?![\\p{L}\\p{N}_])");
    private static final Pattern OPCAO_SEM_SEGREDO = Pattern.compile("(?:stdin|file|path|env)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPCAO = Pattern.compile("--?[A-Za-z][\\w-]*+(?:=|\\s|$)");
    /** O que separa dois textos de uma lista: {@code "--senha", "x"}. */
    private static final Pattern ENTRE_ITENS = Pattern.compile("\\\\*+[\"'`]\\s*+,\\s*+(?=\\\\*+[\"'`])");
    private static final Pattern OPCAO_NA_LISTA = Pattern.compile(
            "\\\\*+[\"'`]-(?:-[A-Za-z][\\w-]*+(?:=|\\\\*+[\"'`])|[A-Za-z]\\\\*+[\"'`])");
    private static final Pattern AUTORIZACAO = Pattern.compile("authorization", Pattern.CASE_INSENSITIVE);
    private static final Pattern ESQUEMA = Pattern.compile("\\\\*+[\"'`]?+(?:bearer|basic|token|apikey|negotiate)[ \\t]++",
            Pattern.CASE_INSENSITIVE);
    /** Com uma barra só também: é como o endereço fica quando chega no lugar de um caminho de arquivo. */
    private static final Pattern PESSOA_NO_ENDERECO = Pattern.compile(":/{1,2}+[^\\s/:@?#\"'`<>]*+:");
    private static final Pattern CHAVE_CONHECIDA = Pattern.compile("gh[oprsu]_[A-Za-z0-9_]++|github_pat_\\w++"
            + "|glpat-[\\w-]++|xox[bp]-[\\w-]++|AKIA[0-9A-Z]{4,}+|AIza[\\w-]{4,}+");
    private static final Pattern TALVEZ_CHAVE = Pattern.compile(
            "(?<![A-Za-z0-9])(?:sk-[\\w-]{6,}+|npm_[A-Za-z0-9]{6,}+(?!_))");
    private static final Pattern JWT = Pattern.compile("(?<![\\w-])eyJ[\\w-]++\\.[\\w-]++\\.[\\w-]*+");
    private static final Pattern COMECO_DO_BLOCO = Pattern.compile("-----BEGIN ([A-Z0-9 ]{0,60}+)-----");
    private static final Pattern FIM_DO_BLOCO = Pattern.compile("-----END [A-Z0-9 ]{0,60}+-----");

    private final String texto;
    private final Marcas marcas;
    private final Valor valor;

    private Mascara(String texto, boolean caminho) {
        this.texto = texto;
        this.marcas = new Marcas(texto);
        this.valor = new Valor(texto, caminho);
    }

    static String esconde(String texto, boolean caminho) {
        Mascara mascara = new Mascara(texto, caminho);
        mascara.marcaBlocos();
        mascara.marcaNomes();
        mascara.marcaAutorizacao();
        mascara.marcaSenhasEmEnderecos();
        new SenhasDoCurl(mascara.texto, mascara.valor).marca(mascara.marcas);
        mascara.marcaChaves();
        mascara.marcas.marcaRepeticoes();
        return mascara.marcas.aplica();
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

    private void marcaNomes() {
        Matcher nome = NOME.matcher(texto);
        int i = 0;
        while (nome.find(i)) {
            // Sem valor depois de "a.b.c", também não há depois de "b.c": seguir do fim evita ler tudo de novo.
            i = fimDoNome(nome.end());
            Faixa segredo = depoisDoSinal(nome.end(), i);
            if (segredo == null) {
                segredo = depoisDaOpcao(nome.start(), i);
            }
            marcas.marca(segredo);
            i = Math.max(i, segredo.fim());
        }
    }

    /** Em "token.github" e "senha.banco.producao", o nome vai até o último pedaço. */
    private int fimDoNome(int inicio) {
        Matcher resto = PONTO_NO_NOME.matcher(texto).region(inicio, texto.length());
        return resto.lookingAt() ? resto.end() : inicio;
    }

    /** O valor depois de "=" ou ":", ou nulo se não houver sinal. */
    private Faixa depoisDoSinal(int ponto, int fimDoNome) {
        if (fimDoNome > ponto && comeca(LINHA_DE_ARQUIVO, fimDoNome)) {
            return null;
        }
        Matcher indice = INDICE.matcher(texto).region(fimDoNome, texto.length());
        int nome = indice.lookingAt() ? indice.end() : fimDoNome;
        int fechado = depoisDasAspas(nome);
        int sinal = valor.espacos(fechado);
        int depois = pulaSinal(sinal);
        if (depois == sinal) {
            return null;
        }
        // Em JSON, o valor pode vir na linha de baixo. Em "token=" seguido de outra linha, ela já é outro comando.
        boolean json = fechado > nome && (valor.letra(sinal) == ':' || valor.letra(depois - 1) == '>');
        return valor.le(json ? pulaLinhas(depois) : valor.espacos(depois));
    }

    private boolean comeca(Pattern padrao, int inicio) {
        return padrao.matcher(texto).region(inicio, texto.length()).useTransparentBounds(true).lookingAt();
    }

    /** Pula "=", ":", ":=", "==" ou "=>". Sem sinal, devolve a mesma posição. */
    private int pulaSinal(int sinal) {
        int i = sinal;
        if (valor.letra(i) == ':' && valor.letra(i + 1) != ':') {
            i++;
        }
        while (valor.letra(i) == '=') {
            i++;
        }
        return i > sinal && valor.letra(i) == '>' ? i + 1 : i;
    }

    private int pulaLinhas(int inicio) {
        int i = inicio;
        while (i < texto.length() && Character.isWhitespace(texto.charAt(i))) {
            i++;
        }
        return i;
    }

    /** Pula o que fecha um nome entre aspas ou colchetes: {@code "senha"}, {@code \"senha\"}, {@code ["senha"]}. */
    private int depoisDasAspas(int fimDoNome) {
        int i = fimDoNome + valor.barras(fimDoNome);
        if (!Valor.aspas(valor.letra(i))) {
            return fimDoNome;
        }
        return valor.letra(i + 1) == ']' ? i + 2 : i + 1;
    }

    /** O valor em "--password x". Vazio se não for uma opção com valor. */
    private Faixa depoisDaOpcao(int inicioDoNome, int fimDoNome) {
        Faixa nada = new Faixa(fimDoNome, fimDoNome);
        int comeco = inicioDoNome;
        while (Character.isLetterOrDigit(valor.letra(comeco - 1)) || "_-.".indexOf(valor.letra(comeco - 1)) >= 0) {
            comeco--;
        }
        if (!texto.startsWith("--", comeco) || OPCAO_SEM_SEGREDO.matcher(texto).region(inicioDoNome, fimDoNome).find()) {
            return nada;
        }
        Matcher entreItens = ENTRE_ITENS.matcher(texto).region(fimDoNome, texto.length());
        if (entreItens.lookingAt()) {
            return comeca(OPCAO_NA_LISTA, entreItens.end()) ? nada : valor.le(entreItens.end());
        }
        int inicio = valor.espacos(fimDoNome);
        return inicio == fimDoNome || comeca(OPCAO, inicio) ? nada : valor.le(inicio);
    }

    private void marcaAutorizacao() {
        Matcher nome = AUTORIZACAO.matcher(texto);
        int i = 0;
        while (nome.find(i)) {
            i = fimDoNome(nome.end());
            Faixa segredo = depoisDoSinal(nome.end(), i);
            if (segredo != null) {
                Faixa credencial = semEsquema(segredo);
                marcas.marca(credencial);
                i = Math.max(i, credencial.fim());
            }
        }
    }

    /** Em "Bearer x", só o "x" é segredo. */
    private Faixa semEsquema(Faixa segredo) {
        Matcher esquema = ESQUEMA.matcher(texto).region(segredo.inicio(), texto.length());
        if (!esquema.lookingAt()) {
            return segredo;
        }
        boolean entreAspas = Valor.aspas(valor.letra(segredo.inicio() - 1));
        return entreAspas ? new Faixa(esquema.end(), segredo.fim()) : valor.le(esquema.end());
    }

    private void marcaSenhasEmEnderecos() {
        Matcher pessoa = PESSOA_NO_ENDERECO.matcher(texto);
        int fimDoEndereco = 0;
        int ultimaArroba = -1;
        int i = 0;
        while (pessoa.find(i)) {
            i = pessoa.end();
            if (i >= fimDoEndereco) {
                fimDoEndereco = i;
                ultimaArroba = -1;
                while (fimDoEndereco < texto.length() && !fechaEndereco(valor.letra(fimDoEndereco))) {
                    ultimaArroba = valor.letra(fimDoEndereco) == '@' ? fimDoEndereco : ultimaArroba;
                    fimDoEndereco++;
                }
            }
            Faixa senha = new Faixa(i, fimDaSenha(i, ultimaArroba));
            marcas.marca(senha);
            i = Math.max(i, senha.fim());
        }
    }

    private static boolean fechaEndereco(char letra) {
        return Character.isWhitespace(letra) || Valor.aspas(letra) || letra == '<' || letra == '>';
    }

    /**
     * Em "servidor:8080/a@b" o que vem depois dos dois-pontos é a porta, e não uma senha. Fora isso, a senha vai até a última
     * arroba, porque pode ter arroba e barra.
     */
    private int fimDaSenha(int inicio, int ultimaArroba) {
        int i = inicio;
        while (Character.isDigit(valor.letra(i))) {
            i++;
        }
        boolean porta = "/?#".indexOf(valor.letra(i)) >= 0;
        return porta ? inicio : ultimaArroba;
    }

    private void marcaChaves() {
        CHAVE_CONHECIDA.matcher(texto).results().forEach(chave -> marcas.marca(new Faixa(chave.start(), chave.end())));
        JWT.matcher(texto).results().forEach(chave -> marcas.marca(new Faixa(chave.start(), chave.end())));
        // "sk-" e "npm_" também começam nome comum: vale se for comprido ou tiver número.
        TALVEZ_CHAVE.matcher(texto).results()
                .filter(chave -> chave.group().length() >= CHAVE_CURTA || chave.group().chars().anyMatch(Character::isDigit))
                .forEach(chave -> marcas.marca(new Faixa(chave.start(), chave.end())));
    }
}
