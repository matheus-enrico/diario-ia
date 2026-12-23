package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha o valor que vem depois de um nome como "senha" ou "token", e a credencial depois de "Authorization". */
final class Nomes {

    // A primeira letra vem antes, sozinha, porque recusa quase todo o texto sem tentar nome por nome.
    private static final Pattern NOME = Pattern.compile("(?=[aAcCpPsStT])(?:(?<credencial>authorization)|senha|password|passwd|pwd|secret"
            + "|token|api[_-]?key|(?:access|private)[_-]?key|credential)[\\p{L}\\p{N}_-]*+", Pattern.CASE_INSENSITIVE);
    private static final Pattern PONTO_NO_NOME = Pattern.compile("\\.[\\p{L}\\p{N}_.-]*+");
    /** O que ainda é do nome em {@code cfg[token]}, {@code cfg["token"][0]} e {@code senha[prod].novo}. */
    private static final Pattern RESTO_DO_NOME = Pattern.compile(
            "(?:%5[Dd]|\\[]|\\\\*+[\"'`]?+]|\\[\\\\{0,7}[\"'`]?+[\\p{L}\\p{N}_.-]{1,60}+\\\\{0,7}[\"'`]?+]"
            + "|\\.[\\p{L}\\p{N}_.-]*+){0,4}+");
    /** Em {@code "Senha do banco": "x"}, o nome vai até as aspas. */
    private static final Pattern RESTO_DA_CHAVE = Pattern.compile("[^\"'`\\\\\\n:=]{1,60}+(?=\\\\*+[\"'`]\\s{0,20}+(?::|=>))");
    /** "Token.java:12" ou "Token.java:[12,5]": o que vem depois dos dois-pontos é a linha do arquivo. */
    private static final Pattern LINHA_DE_ARQUIVO = Pattern.compile("(?<=\\.(?:java|kt|kts|groovy|scala|js|jsx|mjs|cjs|ts|tsx|vue|py|rb"
            + "|go|rs|php|cs|c|h|cc|cpp|hpp|swift|dart|html|css|scss|json|yml|yaml|xml|toml|properties|md|txt|sql|sh|log|csv)):"
            + "\\[?+\\d{1,6}+(?![\\p{L}\\p{N}_])");
    private static final Pattern SINAL = Pattern.compile("(?:[?+]?+=++|:(?!:)=*+)>?+");
    /** Em código, o cabeçalho e o valor podem ser dois textos: {@code ("Authorization", "Bearer x")}. */
    private static final Pattern SINAL_DA_CREDENCIAL = Pattern.compile(SINAL + "|(?<=[\"'`]),(?=\\s*+\\\\*+[\"'`])");
    private static final Pattern LINHAS = Pattern.compile("\\s*+");
    private static final Pattern OPCAO_SEM_SEGREDO = Pattern.compile("(?:stdin|file|path|env)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ESQUEMA = Pattern.compile("(?:bearer|basic|token|apikey|negotiate)[ \\t]++", Pattern.CASE_INSENSITIVE);

    private final Letras letras;
    private final Valor valor;
    private final Palavras palavras;
    private final Yaml yaml;
    private final Argumentos argumentos;
    private final AspasAbertas abertas;
    private final TextoEmVolta emVolta;

    Nomes(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
        this.valor = new Valor(letras, palavras);
        this.yaml = new Yaml(letras, palavras);
        this.argumentos = new Argumentos(letras, palavras);
        this.abertas = new AspasAbertas(letras);
        this.emVolta = new TextoEmVolta(letras, palavras, abertas);
    }

    void marca(Marcas marcas) {
        Matcher nome = NOME.matcher(letras.texto());
        int i = 0;
        while (nome.find(i)) {
            // Sem valor depois de "a.b.c", também não há depois de "b.c": seguir do fim evita ler tudo de novo.
            int fim = Math.max(nome.end(), letras.fim(PONTO_NO_NOME, nome.end()));
            int comeco = comecoDaPalavra(nome.start());
            abertas.ate(comeco);
            int sinal = sinal(nome.end(), fim);
            int depois = letras.fim(nome.group("credencial") == null ? SINAL : SINAL_DA_CREDENCIAL, sinal);
            Faixa segredo = depois < 0
                    ? depoisDaOpcao(comeco, fim)
                    : depoisDoSinal(new Faixa(comeco, fim), sinal, depois, marcas);
            segredo = nome.group("credencial") == null ? segredo : semEsquema(segredo);
            marcas.marca(segredo);
            i = Math.max(fim, segredo.fim());
        }
    }

    private int comecoDaPalavra(int inicio) {
        int i = inicio;
        while (letras.letraOuNumero(i - 1) || "_-.".indexOf(letras.letra(i - 1)) >= 0) {
            i--;
        }
        return i;
    }

    /** Onde estaria o "=" ou ":" do nome, ou -1 se os dois-pontos são de outra coisa. */
    private int sinal(int ponto, int fim) {
        if (fim > ponto && letras.comeca(LINHA_DE_ARQUIVO, fim)) {
            return -1;
        }
        int resto = letras.fim(RESTO_DO_NOME, fim);
        int chave = letras.fim(RESTO_DA_CHAVE, resto);
        int nome = chave < 0 ? resto : chave;
        Aspa fecha = letras.aspa(nome);
        return letras.espacos(fecha == null ? nome : fecha.fim());
    }

    private Faixa depoisDoSinal(Faixa nome, int sinal, int depois, Marcas marcas) {
        int embaixo = letras.fim(LINHAS, depois);
        if (emVolta.mesmaPalavra(nome.inicio())) {
            Aspa fecha = emVolta.fecho(nome.inicio());
            if (fecha == null || fecha.inicio() > depois) {
                return ateFechar(embaixo, fecha);
            }
        }
        // Em JSON, o valor pode vir na linha de baixo. Em "token=" seguido de outra linha, ela já é outro comando.
        boolean json = Aspa.aspas(letras.letra(letras.espacosAntes(sinal) - 1)) && letras.letra(depois - 1) != '=';
        boolean valorDeJson = json && "\"'`\\[{(".indexOf(letras.letra(embaixo)) >= 0;
        Faixa linhas = valorDeJson ? null : emLinhas(nome, sinal, depois, marcas);
        if (linhas != null) {
            return linhas;
        }
        int inicio = json ? embaixo : letras.espacos(depois);
        return valor.le(nome.inicio(), inicio, abertas.ate(inicio), marcas);
    }

    /** O valor que, em YAML, são as linhas de baixo ou o resto desta. Nulo se não é assim. */
    private Faixa emLinhas(Faixa nome, int sinal, int depois, Marcas marcas) {
        int limite = emVolta.limite(depois);
        if (letras.letra(depois - 1) == ':') {
            int fim = yaml.marca(nome.inicio(), depois, limite, abertas, marcas);
            return fim < 0 ? null : new Faixa(fim, fim);
        }
        int inicio = letras.espacos(depois);
        boolean item = letras.letra(sinal) == '=' && letras.aspa(inicio) == null && yaml.item(nome.inicio());
        return item ? yaml.linha(inicio, limite) : null;
    }

    /** Na palavra entre aspas, tudo depois do nome é o valor. Se elas não fecham, até o fim da linha. */
    private Faixa ateFechar(int inicio, Aspa fecha) {
        if (fecha == null) {
            return new Faixa(inicio, letras.fimDaLinha(inicio));
        }
        if (letras.aspa(inicio) != null) {
            Faixa comAspas = palavras.le(inicio, abertas.ate(inicio));
            Aspa ultima = letras.aspa(comAspas.fim());
            if (ultima != null && ultima.fim() == fecha.inicio()) {
                return comAspas;
            }
        }
        return palavras.ateFechar(inicio, fecha, abertas.ate(fecha.fim()));
    }

    /** O valor em "--password x". Vazio se não for uma opção com valor. */
    private Faixa depoisDaOpcao(int comeco, int fim) {
        Faixa nada = new Faixa(fim, fim);
        if (letras.letra(comeco) != '-' || OPCAO_SEM_SEGREDO.matcher(letras.texto()).region(comeco, fim).find()) {
            return nada;
        }
        int inicio = argumentos.seguinte(comeco, fim, abertas);
        return inicio < 0 || argumentos.opcao(inicio) ? nada : argumentos.le(inicio, fim, abertas.ate(inicio));
    }

    /** Em "Bearer x", só o "x" é segredo. */
    private Faixa semEsquema(Faixa segredo) {
        int fim = segredo.vazia() ? -1 : letras.fim(ESQUEMA, segredo.inicio());
        if (fim < 0) {
            return segredo;
        }
        return fim < segredo.fim() ? new Faixa(fim, segredo.fim()) : palavras.le(fim, abertas.ate(fim));
    }
}
