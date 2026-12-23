package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha o valor que vem depois de um nome como "senha" ou "token", e a credencial depois de "Authorization". */
final class Nomes {

    // A primeira letra vem antes, sozinha, porque recusa quase todo o texto sem tentar nome por nome.
    private static final Pattern NOME = Pattern.compile("(?=[aAcCpPsStT])(?:(?<credencial>authorization)|senha|password|passwd|pwd|secret"
            + "|token|api[_-]?key|(?:access|private)[_-]?key|(?<objeto>credential))[\\p{L}\\p{N}_-]*+(?:\\.[\\p{L}\\p{N}_.-]*+)?+",
            Pattern.CASE_INSENSITIVE);
    /** "Token.java:12" ou "Token.java:[12,5]": o que vem depois dos dois-pontos é a linha do arquivo. */
    private static final Pattern LINHA_DE_ARQUIVO = Pattern.compile("(?<=\\.(?:java|kt|kts|groovy|scala|js|jsx|mjs|cjs|ts|tsx|vue|py|rb"
            + "|go|rs|php|cs|c|h|cc|cpp|hpp|swift|dart|html|css|scss|json|yml|yaml|xml|toml|properties|md|txt|sql|sh|log|csv)):"
            + "\\[?+\\d{1,6}+(?![\\p{L}\\p{N}_])");
    /**
     * O que ainda é do nome, em {@code cfg["token"][0]}, {@code senha[prod].novo}, {@code "Senha do banco"},
     * {@code "token:prod"} e {@code **Senha**}, e o sinal. "Token::renova" é código, mas com número pode ser uma senha que começa
     * com dois-pontos.
     */
    private static final Pattern SINAL = Pattern.compile("(?:%5[Dd]|\\[[^\\[\\]\\n]{0,60}+]|\\.[\\p{L}\\p{N}_.-]*+|[]\"'`\\\\*]){0,200}+"
            + "(?:(?:[^\"'`\\\\\\n:=]{1,60}+|:[\\p{L}:._-]{1,60}+)(?=(?:\\\\*+[\"'`]){1,200}+\\s{0,20}+(?::|=>))(?:\\\\*+[\"'`]){1,200}+)?+"
            + "[ \\t]*+(?:(?:\\|\\||\\?\\?|[?+])?+=++|[?!]?+:(?!:)=*+|:(?=:[^\\s\\d]{0,40}+\\d))>?+");
    /** Em Markdown, {@code **Senha:** x}: o que fecha o negrito vem depois do sinal. */
    private static final Pattern MARCACAO = Pattern.compile("[*_`]{1,5}+(?=\\s|\\z)");
    /**
     * Ler a pasta atual não é dar nome a uma senha, venha o que vier depois: {@code $PWD}, {@code ${OLDPWD}}, {@code $(pwd)} e
     * {@code $(cd x && pwd)}. Também não é mostrá-la, em {@code "pwd: $(pwd)"}. Em minúsculas, {@code $pwd = "x"} é uma variável qualquer, e {@code `pwd`: x}, um nome em Markdown.
     */
    private static final Pattern PASTA_ATUAL = Pattern.compile("(?<=\\$\\{?(?:OLD)?)PWD(?!\\w)"
            + "|(?<![\\p{L}\\p{N}_-])(?i:pwd)\\s?[=:]\\s?[\\\\\"']*+(?:\\$\\{?(?:OLD)?PWD}?|\\$\\(pwd(?:\\s-[LP])?\\)|`pwd`)"
            + "[\\\\\"']*+(?=[\\s;&|,)]|\\z)"
            + "|(?<=\\$\\(\\s?|[;&|]\\s{0,3})pwd(?=(?:\\s-[LP])?\\s?\\))"
            + "|(?<=\\$\\{?)pwd(?![\\w.\\[-]|[\"'}\\s]{0,20}+=)"
            + "|(?<=`)pwd(?=`(?:/|[\"']?\\s?(?::|[!=]?=)\\s?[\"']?(?:/|`pwd`)))");
    /** Em código, o cabeçalho e o valor podem ser dois textos: {@code ("Authorization", "Bearer x")}. */
    private static final Pattern CREDENCIAL_SEPARADA = Pattern.compile("(?:\\\\*+[\"'`])++\\s*+,\\s*+(?:\\\\*+[\"'`])++"
            + "(?:(?:bearer|basic|token|apikey|negotiate)\\s|(?=[^\"'`\\d]{0,60}+\\d)[^\\s\"'`]{8,}+)", Pattern.CASE_INSENSITIVE);
    /** Depois de "senha:", o que só existe em YAML: etiqueta, bloco e comentário. */
    private static final Pattern YAML = Pattern.compile("[ \\t]*+(?:[!&][\\w!./-]*+[ \\t]++\\S|[|>][+\\d-]{0,2}+[ \\t]*+(?:#|\\r?+\\n|\\\\)"
            + "|#[^\\n]{0,200}+\\n)");
    /** Em {@code --token abc\":}, "abc" é o valor, e não o resto do nome. */
    private static final Pattern VALOR_DEPOIS_DO_ESPACO = Pattern.compile("[ \\t]++[^\\s:=+?!|]");
    private static final Pattern ESPACOS = Pattern.compile("(?:[ \\t]|\\\\\\r?+\\n)*+");
    private static final Pattern LINHAS = Pattern.compile("\\s*+");
    private static final Pattern ESQUEMA = Pattern.compile("(?:bearer|basic|token|apikey|negotiate)[ \\t]++", Pattern.CASE_INSENSITIVE);
    private static final Pattern OBJETO = Pattern.compile("\\{\\s*+\\\\*+[\"'`][^\"'`\\n]{0,200}+[\"'`]\\s{0,20}+:");
    private static final Pattern OPCAO_SEM_SEGREDO = Pattern.compile("^--(?:no|disabled?)-|(?:stdin|file|path|env)$",
            Pattern.CASE_INSENSITIVE);

    private final String texto;
    private final Valor valor;
    private final Argumento argumento;
    private final Declaracao declaracao;
    private int objetoAte;

    Nomes(String texto, boolean caminho) {
        this.texto = texto;
        this.valor = new Valor(texto, caminho);
        this.argumento = new Argumento(valor);
        this.declaracao = new Declaracao(valor);
    }

    void marca(Marcas marcas) {
        Matcher nome = NOME.matcher(texto);
        int i = 0;
        while (!marcas.tudo() && i <= texto.length() && nome.find(i)) {
            i = valor.fim(PASTA_ATUAL, nome.start());
            if (i < 0) {
                Faixa segredo = valor.comeca(LINHA_DE_ARQUIVO, nome.end()) ? Faixa.nada(nome.end()) : segredo(nome);
                marcas.marca(segredo);
                i = Math.max(nome.end(), segredo.fim());
            }
        }
    }

    private Faixa segredo(Matcher nome) {
        int palavra = comecoDaPalavra(nome.start());
        int sinal = sinal(palavra, nome.end());
        boolean credencial = nome.group("credencial") != null;
        if (credencial && valor.comeca(CREDENCIAL_SEPARADA, nome.end())) {
            return Faixa.TUDO;
        }
        if (sinal < 0) {
            return semSinal(palavra, nome.end());
        }
        int inicio = inicio(palavra, sinal);
        if (inicio < 0) {
            return Faixa.TUDO;
        }
        if (nome.group("objeto") != null && valor.comeca(OBJETO, inicio)) {
            return objeto(inicio);
        }
        Faixa segredo = credencial ? semEsquema(palavra, inicio) : valor.le(palavra, inicio);
        return declaracao.continua(sinal, segredo) ? Faixa.TUDO : segredo;
    }

    /** Onde termina o sinal, ou -1 se não há um. */
    private int sinal(int palavra, int fimDoNome) {
        boolean opcao = valor.letra(palavra) == '-' && valor.comeca(VALOR_DEPOIS_DO_ESPACO, fimDoNome);
        return opcao ? -1 : valor.fim(SINAL, fimDoNome);
    }

    private int comecoDaPalavra(int inicio) {
        int i = inicio;
        while (Character.isLetterOrDigit(valor.letra(i - 1)) || "_-.".indexOf(valor.letra(i - 1)) >= 0) {
            i--;
        }
        // Em "\n--senha", o "n" é da quebra de linha escrita com letras.
        return i < inicio && valor.letra(i - 1) == '\\' ? i + 1 : i;
    }

    /**
     * Onde começa o valor, ou -1 se ele está nas linhas de baixo. Entre aspas, em JSON e depois de um "=", dá para ler ali. Sem
     * aspas, depois de um "=", a linha de baixo é outra coisa.
     */
    private int inicio(int palavra, int sinal) {
        boolean doisPontos = valor.letra(sinal - 1) == ':';
        int depois = doisPontos ? depoisDaMarcacao(palavra, sinal) : sinal;
        int embaixo = valor.fim(LINHAS, depois);
        int aoLado = valor.fim(ESPACOS, depois);
        boolean outraLinha = embaixo > aoLado && embaixo < texto.length();
        if (outraLinha && Aspas.aspas(valor.letra(embaixo)) && (!doisPontos || daParaLer(palavra, sinal, embaixo))) {
            return embaixo;
        }
        return doisPontos && (outraLinha || valor.comeca(YAML, depois)) ? -1 : aoLado;
    }

    private boolean daParaLer(int palavra, int sinal, int aspas) {
        return nomeEntreAspas(sinal) || valor.fecha(palavra, aspas);
    }

    /** Uma letra só pode ser outra coisa, como em {@code ls token:* x}: só é marcação se também estiver antes do nome. */
    private int depoisDaMarcacao(int palavra, int sinal) {
        int fim = valor.fim(MARCACAO, sinal);
        boolean abriu = valor.letra(palavra - 1) == valor.letra(sinal) || valor.letra(palavra) == valor.letra(sinal);
        return abriu || fim > sinal + 1 ? Math.max(sinal, fim) : sinal;
    }

    private boolean nomeEntreAspas(int sinal) {
        int i = sinal - 1;
        while (valor.letra(i - 1) == ' ' || valor.letra(i - 1) == '\t') {
            i--;
        }
        return Aspas.aspas(valor.letra(i - 1));
    }

    /** Em "Bearer x", só o "x" é segredo. */
    private Faixa semEsquema(int palavra, int inicio) {
        int solto = valor.fim(ESQUEMA, inicio);
        Faixa segredo = valor.le(palavra, Math.max(inicio, solto));
        // O TUDO começa no começo do texto, e não onde está o segredo: ali não há esquema a tirar.
        int fim = segredo.vazia() || segredo.equals(Faixa.TUDO) ? -1 : valor.fim(ESQUEMA, segredo.inicio());
        return fim < 0 || fim >= segredo.fim() ? segredo : new Faixa(fim, segredo.fim());
    }

    /** Só "credentials" costuma dar nome a um objeto com dados comuns. Um valor comprido dentro dele, com letra e número, não é. */
    private Faixa objeto(int inicio) {
        int desde = Math.max(inicio, objetoAte);
        if (inicio >= objetoAte) {
            int fecha = texto.indexOf('}', inicio);
            objetoAte = fecha < 0 ? texto.length() : fecha;
        }
        return Marcas.temComprido(texto, new Faixa(desde, objetoAte)) ? Faixa.TUDO : Faixa.nada(inicio);
    }

    /** O valor em "--password x", ou o de uma declaração. */
    private Faixa semSinal(int palavra, int fim) {
        if (valor.letra(palavra) != '-') {
            return declaracao.semSinal(fim) ? Faixa.TUDO : Faixa.nada(fim);
        }
        if (OPCAO_SEM_SEGREDO.matcher(texto).region(palavra, fim).find()) {
            return Faixa.nada(fim);
        }
        int inicio = argumento.seguinte(palavra, fim);
        return inicio == Argumento.NENHUM ? Faixa.nada(fim) : valor.le(palavra, inicio);
    }
}
