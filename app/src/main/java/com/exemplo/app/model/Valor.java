package com.exemplo.app.model;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lê o segredo que começa numa posição. Só diz onde ele termina quando não há dúvida; senão, é {@link Faixa#TUDO}. */
final class Valor {

    private static final String LETRA = "\\$\\{\\w{1,60}+}|[^\\s&;|,<>\"'`\\\\()\\[\\]{}";
    /** Até um espaço, com a pontuação da frase antes dele, ou até "&&" e "||". Em "ab;cd", o ";" pode ser da senha. */
    private static final Pattern SOLTO = Pattern.compile("(?<valor>(?:" + LETRA + "])*+)"
            + "(?:[)\\]}.:;,&|<>]*+(?=\\s|\\z)|[)\\]}]*+(?=&&|\\|\\|))");
    /** Num caminho, a barra encerra o segredo: o que vem depois é o nome de outra pasta. */
    private static final Pattern NUM_CAMINHO = Pattern.compile("(?<valor>(?:" + LETRA + "/])*+)(?=/|\\z)");
    private static final Pattern DEPOIS_DAS_ASPAS = Pattern.compile("[)\\]}]*+(?:[\\s;&|<>]|\\z|[.,:!?]++(?:\\s|\\z))");
    /** Em JSON sem espaços, depois da vírgula vem outro campo: {@code "x","nome":}. */
    private static final Pattern OUTRO_CAMPO = Pattern.compile("[)\\]}]*+,[\"'{]");
    /** Depois das aspas que já estavam abertas, o texto acaba ou vem outra coisa. Colado, seria o resto do valor. */
    private static final Pattern FIM_DO_TEXTO = Pattern.compile("(?:\\\\*+[\"'`])*+(?:[\\s,;:.)\\]}&|<>]|\\\\++[nrt]|\\z)");
    /** Em {@code """x"""}, as duas primeiras aspas não são um valor vazio. */
    private static final Pattern VAZIO = Pattern.compile("(?:('\\\\''|\\\\*+[\"'`])\\1(?!\\1\\s*+\\S)|\\[\\s*+]|\\(\\s*+\\)|\\{\\s*+})" + FIM_DO_TEXTO);
    private static final Pattern NADA = Pattern.compile("(?:\\s|\\\\++[nrt])*+\\z");
    /** As das aspas, e as quebras de linha escritas com letras, como em {@code printf "Senha:\n"}. */
    private static final Pattern BARRAS = Pattern.compile("(?:\\\\++[nrt])*+\\\\*+");
    private static final Pattern MAIS_DE_UM = Pattern.compile("[&;|,<>\\\\]");
    /** Entre estas aspas há um comando, que se lê como se estivesse solto. */
    private static final Pattern RODA_COMANDO = Pattern.compile("(?<![\\w.-])(?:ba|da|z|k)?sh[ \\t]++(?:-\\w++[ \\t]++){0,3}?-\\w*c[ \\t]++$");
    /** {@code -e "}, {@code --set="} e {@code X="}. Em {@code su -c "}, pode ser um comando. */
    private static final Pattern RECEBE_UM_VALOR = Pattern.compile("(?:=|(?<!\\S)-(?:-[\\w-]++|\\w*[\\w&&[^c]])[ \\t]++)$");
    private static final int ANTES = 80;
    /** Só pontuação, e nada depois: não há valor ali, estejam as aspas como estiverem. */
    private static final Pattern SEM_VALOR = Pattern.compile("[.:;,&|<>]*+(?:\\s|\\z)");
    private static final Pattern UMA_ASPA = Pattern.compile("'\\\\''|\\\\*+[\"'`]");
    /** Como fica uma aspa que abre: nada colado antes, e algo colado depois. */
    private static final Pattern ABRE = Pattern.compile("(?<=^|[\\s=(\\[{,:;|&$<>+\"'`]|(?<![\\p{L}\\p{N}_])[bfruBFRU])"
            + "(?:'\\\\''|\\\\*+[\"'`])(?![\\s;&|),]|\\z)");
    private static final int PERTO = 100;

    private final String texto;
    private final Aspas aspas;
    private final boolean caminho;
    private final boolean duvidosas;

    Valor(String texto, boolean caminho) {
        this.texto = texto;
        this.aspas = new Aspas(texto);
        this.caminho = caminho;
        this.duvidosas = TextoDificil.aspasConfusas(texto);
    }

    /**
     * Se há um valor ali depende só do que está em volta. As aspas do texto anterior dizem onde ele acaba, e se dá para confiar.
     *
     * @param palavra onde começa a palavra que tem o nome do valor
     */
    Faixa le(int palavra, int inicio) {
        aspas.ate(inicio);
        if (comeca(SEM_VALOR, inicio) || comeca(VAZIO, inicio) && !coladoEmAspas(palavra, inicio + 2)) {
            return Faixa.nada(inicio);
        }
        int depoisDasBarras = fim(BARRAS, inicio);
        boolean comBarras = depoisDasBarras > inicio;
        if (!Aspas.aspas(letra(depoisDasBarras))) {
            return aspas.abriu() < 0 ? solto(inicio) : entreAspas(palavra, inicio);
        }
        if (fecha(palavra, depoisDasBarras)) {
            return comeca(FIM_DO_TEXTO, depoisDasBarras + 1) ? Faixa.nada(inicio) : Faixa.TUDO;
        }
        return comBarras ? Faixa.TUDO : comAspas(inicio);
    }

    /** Se ali fecham as aspas que já estavam abertas, como em {@code read -p "Senha: "}. */
    boolean fecha(int palavra, int posicao) {
        aspas.ate(posicao);
        return Aspas.aspas(letra(posicao)) && (duvidosas ? abriuPerto(palavra, posicao) : aspas.fecha(posicao));
    }

    /** Se, na linha do nome, a aspa igual mais próxima parece abrir. Não conta com nada do que veio antes dessa linha. */
    private boolean abriuPerto(int palavra, int posicao) {
        int desde = palavra;
        while (posicao - desde < PERTO && desde > 0 && letra(desde - 1) != '\n') {
            desde--;
        }
        Map<String, Integer> ultimas = new HashMap<>();
        Matcher aspa = UMA_ASPA.matcher(texto).region(desde, texto.length());
        while (aspa.find() && aspa.end() <= posicao) {
            ultimas.put(aspa.group(), aspa.start());
        }
        Integer anterior = ultimas.get(aspa.group());
        return anterior != null && comeca(ABRE, anterior);
    }

    /** Em {@code ""'x'}, o terminal junta os dois pedaços. */
    private boolean coladoEmAspas(int palavra, int posicao) {
        return Aspas.aspas(letra(posicao)) && !fecha(palavra, posicao);
    }

    private Faixa solto(int inicio) {
        Matcher solto = (caminho ? NUM_CAMINHO : SOLTO).matcher(texto).region(inicio, texto.length());
        return solto.lookingAt() ? semPonto(inicio, solto.end("valor")) : Faixa.TUDO;
    }

    /** Nenhuma parte é lida duas vezes: a busca pelo próximo nome segue depois do fechamento, ou acaba no TUDO. */
    private Faixa comAspas(int abre) {
        int fecha = aspas.fechamento(abre);
        if (!acabaEm(abre, fecha)) {
            return Faixa.TUDO;
        }
        return comeca(NADA, abre + 1, fecha) ? Faixa.nada(fecha) : new Faixa(abre + 1, fecha);
    }

    /** Se nada vem colado depois das aspas: em {@code "abc"def}, o terminal junta os dois pedaços. */
    private boolean acabaEm(int abre, int fecha) {
        return fecha >= 0
                && (comeca(DEPOIS_DAS_ASPAS, fecha + 1) || depoisDeDoisPontos(abre) && comeca(OUTRO_CAMPO, fecha + 1));
    }

    private boolean depoisDeDoisPontos(int inicio) {
        int i = inicio;
        while (i > 0 && Character.isWhitespace(letra(i - 1))) {
            i--;
        }
        return letra(i - 1) == ':';
    }

    /** O nome e o valor estão entre as mesmas aspas. Com um espaço depois, só não há dúvida se elas guardam um valor só. */
    private Faixa entreAspas(int palavra, int inicio) {
        int fecha = aspas.fechamentoDasDeFora();
        int limite = fecha < 0 ? texto.length() : fecha;
        Matcher solto = SOLTO.matcher(texto).region(inicio, limite);
        if (!solto.lookingAt() || !acabaEm(aspas.abriu(), fecha)) {
            return Faixa.TUDO;
        }
        Faixa valor = semPonto(inicio, solto.end("valor"));
        if (valor.vazia() || comeca(NADA, solto.end(), limite) || antesDasAspas(RODA_COMANDO)) {
            return valor;
        }
        return guardamUmSo(palavra, new Faixa(inicio, limite)) ? new Faixa(inicio, limite) : Faixa.TUDO;
    }

    private boolean guardamUmSo(int palavra, Faixa conteudo) {
        return palavra == aspas.abriu() + 1 && (letra(palavra) == '-' || antesDasAspas(RECEBE_UM_VALOR))
                && !MAIS_DE_UM.matcher(texto).region(conteudo.inicio(), conteudo.fim()).find();
    }

    private boolean antesDasAspas(Pattern padrao) {
        return padrao.matcher(texto.substring(Math.max(0, aspas.abriu() - ANTES), aspas.abriu())).find();
    }

    /** O ponto do fim é da frase. */
    private Faixa semPonto(int inicio, int fim) {
        int i = fim;
        while (i > inicio && (letra(i - 1) == '.' || letra(i - 1) == ':')) {
            i--;
        }
        return new Faixa(inicio, i);
    }

    /** Fora do texto, toda letra é uma quebra de linha. */
    char letra(int posicao) {
        return posicao >= 0 && posicao < texto.length() ? texto.charAt(posicao) : '\n';
    }

    boolean comeca(Pattern padrao, int inicio) {
        return fim(padrao, inicio) >= 0;
    }

    private boolean comeca(Pattern padrao, int inicio, int limite) {
        return padrao.matcher(texto).region(inicio, limite).lookingAt();
    }

    /** Onde termina o que o padrão aceita a partir dali, ou -1 se não aceita nada. */
    int fim(Pattern padrao, int inicio) {
        Matcher achado = padrao.matcher(texto).region(inicio, texto.length()).useTransparentBounds(true);
        return achado.lookingAt() ? achado.end() : -1;
    }
}
