package com.exemplo.app.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha o valor que vem depois de um nome como "senha" ou "token", e a credencial depois de "Authorization". */
final class Nomes {

    // A primeira letra vem antes, sozinha, porque recusa quase todo o texto sem tentar nome por nome.
    private static final Pattern NOME = Pattern.compile("(?=[aAcCpPsStT])(?:(?<credencial>authorization)|senha|password|passwd|pwd|secret"
            + "|token|api[_-]?key|(?:access|private)[_-]?key|credential)[\\p{L}\\p{N}_-]*+", Pattern.CASE_INSENSITIVE);
    private static final Pattern OUTRO_NOME = Pattern.compile("(?:" + NOME + ")[\"'`\\\\\\]]{0,4}+\\s{0,4}+[=:]\\s{0,4}+[\"'`\\\\]{0,4}+",
            Pattern.CASE_INSENSITIVE);
    /** Cada um lê o resto do texto escondido: muitos assim só aparecem em texto feito para travar. */
    private static final int MAIS_DE_DENTRO = 50;
    private static final Pattern PONTO_NO_NOME = Pattern.compile("\\.[\\p{L}\\p{N}_.-]*+");
    /** O que ainda é do nome em {@code cfg[token]}, {@code cfg["token"][0]} e {@code senha[prod].novo}. */
    private static final Pattern RESTO_DO_NOME = Pattern.compile(
            "(?:%5[Dd]|\\[]|" + Letras.ASPAS + "?+]|\\[" + Letras.ASPAS + "?+[\\p{L}\\p{N}_.-]{1,60}+" + Letras.ASPAS + "?+]"
            + "|\\.[\\p{L}\\p{N}_.-]*+){0,4}+");
    /** Em {@code "Senha do banco": "x"} e {@code "token:prod": "x"}, o nome vai até as aspas. Com número, já pode ser segredo. */
    private static final Pattern RESTO_DA_CHAVE = Pattern.compile("(?:[^\"'`\\\\\\n:=]{1,60}+|:[\\p{L}:._-]{1,60}+)(?="
            + Letras.ASPAS + "\\s{0,20}+(?::|=>))");
    /** "Token.java:12" ou "Token.java:[12,5]": o que vem depois dos dois-pontos é a linha do arquivo. */
    private static final Pattern LINHA_DE_ARQUIVO = Pattern.compile("(?<=\\.(?:java|kt|kts|groovy|scala|js|jsx|mjs|cjs|ts|tsx|vue|py|rb"
            + "|go|rs|php|cs|c|h|cc|cpp|hpp|swift|dart|html|css|scss|json|yml|yaml|xml|toml|properties|md|txt|sql|sh|log|csv)):"
            + "\\[?+\\d{1,6}+(?![\\p{L}\\p{N}_])");
    /** "Token::renova" é código, mas com número pode ser uma senha que começa com dois-pontos. */
    private static final Pattern SINAL = Pattern.compile("(?:[?+]?+=++|:(?!:)=*+|:(?=:[^\\s\\d]{0,40}+\\d))>?+");
    /** Em código, o cabeçalho e o valor podem ser dois textos: {@code ("Authorization", "Bearer x")}. */
    private static final Pattern SINAL_DA_CREDENCIAL = Pattern.compile(SINAL + "|(?<=[\"'`]),(?=\\s*+" + Letras.ASPAS + ")");
    private static final String COMECAM_VALOR = "\"'`\\[{(";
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
    private int deDentro;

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
            guardaOsDeDentro(segredo, marcas);
            i = Math.max(fim, segredo.fim());
        }
    }

    /** Em "token=x&senha=y", tudo depois do primeiro nome some, mas o "y" também é um segredo que pode se repetir. */
    private void guardaOsDeDentro(Faixa segredo, Marcas marcas) {
        Matcher outro = OUTRO_NOME.matcher(letras.texto()).region(segredo.inicio(), Math.max(segredo.inicio(), segredo.fim()));
        while (deDentro < MAIS_DE_DENTRO && outro.find()) {
            deDentro++;
            marcas.guardaComeco(new Faixa(outro.end(), segredo.fim()));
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
        boolean noTexto = emVolta.mesmaPalavra(nome.inicio(), depois);
        Aspa fecha = noTexto ? emVolta.fecho(nome.inicio()) : null;
        int embaixo = letras.fim(LINHAS, depois);
        boolean json = json(sinal, depois);
        Faixa linhas = json && COMECAM_VALOR.indexOf(letras.letra(embaixo)) >= 0 ? null : emLinhas(nome, sinal, depois, marcas);
        if (linhas != null) {
            return linhas;
        }
        int inicio = yaml.depoisDaEtiqueta(json || noTexto ? embaixo : letras.espacos(depois), marcas);
        return noTexto && !temAspas(inicio) ? ateFechar(inicio, fecha) : valor.le(nome.inicio(), inicio, abertas.ate(inicio), marcas);
    }

    /** Em JSON, o valor pode vir na linha de baixo. Em "token=" seguido de outra linha, ela já é outro comando. */
    private boolean json(int sinal, int depois) {
        return Aspa.aspas(letras.letra(letras.espacosAntes(sinal) - 1)) && letras.letra(depois - 1) != '=';
    }

    /** O valor que, em YAML, são as linhas de baixo ou o resto desta. Nulo se não é assim. */
    private Faixa emLinhas(Faixa nome, int sinal, int depois, Marcas marcas) {
        abertas.ate(depois);
        int limite = emVolta.limite(depois);
        if (letras.letra(depois - 1) == ':') {
            int fim = yaml.marca(nome.inicio(), depois, limite, abertas, marcas);
            return fim < 0 ? null : new Faixa(fim, fim);
        }
        int inicio = letras.espacos(depois);
        boolean item = letras.letra(sinal) == '=' && letras.aspa(inicio) == null && yaml.item(nome.inicio());
        return item ? yaml.linha(inicio, limite) : null;
    }

    /** Se o valor tem aspas próprias, que dizem onde ele acaba. */
    private boolean temAspas(int inicio) {
        Aspa abre = letras.aspa(inicio);
        return abre != null && !abertas.ate(inicio).fecha(abre) && palavras.fechamento(abre, abertas) != null;
    }

    /** Na palavra entre aspas, tudo depois do nome é o valor. Se elas não fecham, até o fim da linha. */
    private Faixa ateFechar(int inicio, Aspa fecha) {
        return fecha == null
                ? new Faixa(inicio, letras.fimDaLinha(inicio))
                : palavras.ateFechar(inicio, fecha, abertas.ate(fecha.fim()));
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
