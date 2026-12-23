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
    private static final Pattern RESTO_DO_NOME = Pattern.compile("\\.[\\w.-]*+");
    private static final Pattern OPCAO_SEM_SEGREDO = Pattern.compile("(?:stdin|file|path|env)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPCAO = Pattern.compile("--?[A-Za-z][\\w-]*+(?:=|\\s|$)");
    private static final Pattern AUTORIZACAO = Pattern.compile("authorization", Pattern.CASE_INSENSITIVE);
    private static final Pattern ESQUEMA = Pattern.compile("\\\\*+[\"'`]?+(?:bearer|basic|token|apikey|negotiate)[ \\t]++",
            Pattern.CASE_INSENSITIVE);
    /** Com uma barra só também: é como o endereço fica quando chega no lugar de um caminho de arquivo. */
    private static final Pattern PESSOA_NO_ENDERECO = Pattern.compile(":/{1,2}+[^\\s/:@?#\"'`<>]*+:");
    /** Só a senha do curl: em "docker run -u 1000:1000" não há segredo. */
    private static final Pattern PESSOA_DO_CURL = Pattern.compile("(?=[-cdp])(?<![^\\s;&|(/\"'`])(?:(curl|docker|podman)(?=\\s)"
            + "|(?:-[a-tv-zA-TV-Z]*+[uU]|--(?:proxy-)?+user(?=[\\s=]))[ \\t=]*+[\"']?+[^\\s:\"']*+:)");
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
        mascara.marcaSenhasDoCurl();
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
            Faixa segredo = depoisDoSinal(nome.end(), true);
            if (segredo == null) {
                segredo = depoisDaOpcao(nome);
            }
            marcas.marca(segredo);
            i = Math.max(nome.end(), segredo.fim());
        }
    }

    /** O valor depois de "=" ou ":", ou nulo se não houver sinal. */
    private Faixa depoisDoSinal(int fimDoNome, boolean podeSerDoTerminal) {
        Matcher resto = RESTO_DO_NOME.matcher(texto).region(fimDoNome, texto.length());
        // Em "Token.java:12" o que vem depois dos dois-pontos não é valor; em "token.github=x", é.
        boolean comPonto = resto.lookingAt();
        int fechado = depoisDasAspas(comPonto ? resto.end() : fimDoNome);
        int sinal = valor.espacos(fechado);
        int depois = pulaSinal(sinal, !comPonto);
        if (depois == sinal) {
            return null;
        }
        // Em JSON, o valor pode vir na linha de baixo.
        int inicio = fechado > fimDoNome ? pulaLinhas(depois) : valor.espacos(depois);
        boolean doTerminal = podeSerDoTerminal && sinal == fechado && inicio == depois && valor.letra(sinal) == '=';
        return valor.le(inicio, doTerminal);
    }

    /** Pula "=", ":", ":=", "==" ou "=>". Sem sinal, devolve a mesma posição. */
    private int pulaSinal(int sinal, boolean aceitaDoisPontos) {
        int i = sinal;
        if (aceitaDoisPontos && valor.letra(i) == ':' && valor.letra(i + 1) != ':') {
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
    private Faixa depoisDaOpcao(Matcher nome) {
        Faixa nada = new Faixa(nome.end(), nome.end());
        int comeco = nome.start();
        while (Character.isLetterOrDigit(valor.letra(comeco - 1)) || "_-".indexOf(valor.letra(comeco - 1)) >= 0) {
            comeco--;
        }
        int inicio = valor.espacos(nome.end());
        boolean temValor = texto.startsWith("--", comeco) && inicio > nome.end()
                && !OPCAO_SEM_SEGREDO.matcher(nome.group()).find()
                && !OPCAO.matcher(texto).region(inicio, texto.length()).lookingAt();
        return temValor ? valor.le(inicio, true) : nada;
    }

    private void marcaAutorizacao() {
        Matcher nome = AUTORIZACAO.matcher(texto);
        Matcher esquema = ESQUEMA.matcher(texto);
        int i = 0;
        while (nome.find(i)) {
            i = nome.end();
            Faixa segredo = depoisDoSinal(i, false);
            if (segredo != null) {
                // Entre aspas, a faixa começa depois delas e já vai até o fim.
                boolean comEsquema = esquema.region(segredo.inicio(), texto.length()).lookingAt();
                Faixa credencial = comEsquema ? valor.le(esquema.end(), false) : segredo;
                marcas.marca(credencial);
                i = Math.max(i, credencial.fim());
            }
        }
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
            marcas.marca(new Faixa(i, fimDaSenha(i, ultimaArroba)));
        }
    }

    private static boolean fechaEndereco(char letra) {
        return Character.isWhitespace(letra) || Valor.aspas(letra) || letra == '<' || letra == '>';
    }

    /** Em "servidor:8080/a@b" o que vem depois dos dois-pontos é a porta, e não uma senha. */
    private int fimDaSenha(int inicio, int ultimaArroba) {
        int i = inicio;
        int arroba = -1;
        boolean porta = true;
        while (i < ultimaArroba + 1 && "/?#".indexOf(valor.letra(i)) < 0) {
            arroba = valor.letra(i) == '@' ? i : arroba;
            porta &= Character.isDigit(valor.letra(i));
            i++;
        }
        if (arroba >= 0) {
            return arroba;
        }
        return porta ? inicio : ultimaArroba;
    }

    private void marcaSenhasDoCurl() {
        Matcher achado = PESSOA_DO_CURL.matcher(texto);
        boolean noCurl = false;
        int i = 0;
        while (achado.find(i)) {
            i = achado.end();
            if (achado.group(1) != null) {
                noCurl = "curl".equals(achado.group(1));
            } else if (noCurl) {
                Faixa segredo = senhaDoCurl(achado);
                marcas.marca(segredo);
                i = Math.max(i, segredo.fim());
            }
        }
    }

    /** Em 'ana:minha senha', as aspas abrem antes do nome da pessoa. */
    private Faixa senhaDoCurl(Matcher achado) {
        for (int i = achado.start(); i < achado.end(); i++) {
            if (Valor.aspas(valor.letra(i))) {
                return new Faixa(achado.end(), Math.max(achado.end(), valor.le(i, true).fim()));
            }
        }
        return valor.le(achado.end(), true);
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
