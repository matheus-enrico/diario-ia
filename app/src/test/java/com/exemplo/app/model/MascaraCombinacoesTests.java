package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Os consertos de tempo anteriores supunham que o texto hostil repete um só pedaço, e que por isso bastava lembrar a última
 * busca para a frente. Aqui os pedaços se alternam: se a suposição voltar, alguma combinação leva o quadrado do tempo.
 */
@Order(Integer.MAX_VALUE - 1)
class MascaraCombinacoesTests {

    private static final long SEMENTE = 7;
    private static final int SORTEADAS = 12_000;
    private static final int CURTAS = 300_000;
    private static final int PEQUENO = 8 * 1024;
    private static final int GRANDE = 4 * PEQUENO;
    /** Na primeira peneira, os dois textos são oito vezes menores. */
    private static final int PENEIRA = PEQUENO / 8;
    /** Quatro vezes o texto leva umas quatro vezes o tempo. Ao quadrado, seriam dezesseis. */
    private static final int VEZES = 9;
    /** Abaixo disso, a medida é só ruído: um texto deste tamanho leva um ou dois milissegundos. */
    private static final long POUCO = 15_000_000;
    /**
     * Quem passa de VEZES e de POUCO nos textos maiores passa destes nos da peneira. Se 4a + 16b é 9 vezes a + b, então b é 5/7 de
     * a. Em textos oito vezes menores, essa parte pesa oito vezes menos, e a conta dá 4,98 em vez de 9. E, em um texto oito vezes
     * menor, o tempo é no máximo 64 vezes menor. Os dois têm folga, porque o tamanho dos textos não é exato.
     */
    private static final double VEZES_NA_PENEIRA = 4.7;
    private static final long POUCO_NA_PENEIRA = POUCO / 80;
    /** Daqui em diante o ruído não pesa, e uma medida basta: um texto grande ao quadrado leva muitos segundos. */
    private static final long SEM_RUIDO = 1_000_000_000;
    private static final int TENTATIVAS = 4;
    /** Uma combinação inteira leva milésimos de segundo de processador: a que chega aqui não vai acabar. */
    private static final Duration PRESA = Duration.ofSeconds(10);
    private static final int BASTAM = 10;
    private static final ThreadMXBean PROCESSADOR = ManagementFactory.getThreadMXBean();

    private static final List<String> PEDACOS = List.of("pwd=x ", "pwd=\"x\" ", "pwd='x' ", "pwd=", "pwd: ", "\"pwd\": \"x\", ", "--pwd x ",
            "--pwd \"x\" ", "--pwd ", "token:", "Authorization: Bearer x ", "authorization: ", "basic ", "token x", "credential={\"a\":",
            "$(pwd):", "$PWD", "$PWD-", "`pwd`:/a ", "**senha:** x ", "**senha**: x ", "senha", "\"", "'", "`", "\\\"", "\\'", "'\\''", "\\", "\\n", "\\r", "\n",
            " ", "a", "a1b2c3d4 ", ".", ":", "/", "=", ",", ";", "&&", "|", ">", "- ", "#", "@", "%3D", "[", "]", "(", ")", "{", "}", "$(",
            "token: x y ", " = ", "token x ", ", \"x\"", "|| \"x\"", "? ", "if x ", "value: ", "\" {", "$(curl x; ",
            "curl ", "curl -u ana:x ", "-u ", "-u a:b ", "-u \"a:b\" ", "-uana:x", "; docker ", "://", "://a:b@h ", ":\\/\\/a:", "ghp" + "_a1 ",
            "sk" + "-a1b2c3 ", "npm" + "_a1b2c3 ", "ey" + "Ja.b.c ", "ey" + "J", "-----BEGIN PRIVATE" + " KEY-----", "-----END PRIVATE" + " KEY-----");
    /** O que vem antes e depois das repetições. Um valor que não fecha some logo, e esconderia a demora em ler o que há nele. */
    private static final List<List<String>> EM_VOLTA = List.of(List.of("", ""), List.of("", "\"'`]}@ -----END PRIVATE" + " KEY-----"),
            List.of("sh -c '", "'"), List.of("sh -c \"", "\""), List.of("pwd=\"", "\""), List.of("pwd='abc ", "'"),
            List.of("{\"pwd\": \"", "\"}"), List.of("curl -u \"ana:", "\""), List.of("curl ", ":@"), List.of("://a:", "@h"),
            List.of("basic ", ""), List.of("-----BEGIN PRIVATE" + " KEY-----", ""));

    /** Reprovou no GitHub sem levar o quadrado: um tamanho tinha repetições pares, e o outro, ímpares. */
    private static final Combinacao SO_UM_DEGRAU = new Combinacao(List.of("-----BEGIN PRIVATE" + " KEY-----", ""), "--pwd \"x\" @--pwd x \" {", 1);

    /**
     * Com um número ímpar de repetições pode sobrar uma aspa aberta, e aí a leitura segue por outro caminho, umas cinco vezes mais
     * caro. Só se comparam textos com a mesma sobra: senão, essa diferença parece o quadrado, ou o esconde.
     */
    private record Combinacao(List<String> emVolta, String meio, int sobra) {

        static Stream<Combinacao> de(List<String> emVolta, String meio) {
            boolean comAspas = meio.chars().anyMatch(letra -> Aspas.aspas((char) letra));
            return IntStream.rangeClosed(0, comAspas ? 1 : 0).mapToObj(sobra -> new Combinacao(emVolta, meio, sobra));
        }

        int repeticoes(int tamanho) {
            return tamanho / meio.length() / 2 * 2 + sobra;
        }

        String texto(int repeticoes) {
            return emVolta.getFirst() + meio.repeat(repeticoes) + emVolta.getLast();
        }
    }

    /** Cada combinação tem o seu limite, {@link #PRESA}: o do teste só precisa caber todas. */
    @Test
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    void combinacaoRepetidaNaoLevaOQuadradoDoTempo() throws InterruptedException {
        Random sorte = new Random(SEMENTE);
        List<Combinacao> combinacoes = new ArrayList<>();
        // Todos os pares, em todos os lugares, e então combinações maiores, ao acaso. Repetidos, "ab" e "ba" são o mesmo texto.
        for (int i = 0; i < PEDACOS.size(); i++) {
            for (String outro : PEDACOS.subList(i, PEDACOS.size())) {
                String par = PEDACOS.get(i) + outro;
                EM_VOLTA.forEach(emVolta -> Combinacao.de(emVolta, par).forEach(combinacoes::add));
            }
        }
        IntStream.range(0, SORTEADAS).forEach(i ->
                Combinacao.de(um(sorte, EM_VOLTA), pedacos(sorte, 3 + sorte.nextInt(3))).forEach(combinacoes::add));
        Combinacao.de(SO_UM_DEGRAU.emVolta(), SO_UM_DEGRAU.meio()).forEach(combinacoes::add);

        Optional<Combinacao> lenta = PrimeiroLento.procura(combinacoes, PRESA, combinacao ->
                cresce(combinacao, PENEIRA, VEZES_NA_PENEIRA, POUCO_NA_PENEIRA) && cresce(combinacao, PEQUENO, VEZES, POUCO),
                MascaraCombinacoesTests::cresceDemais);

        assertThat(lenta).as("combinação que leva o quadrado do tempo, semente %d", SEMENTE).isEmpty();
    }

    @Test
    void combinacaoQueSoTemUmDegrauNaoEConfundidaComOQuadrado() {
        assertThat(cresceDemais(SO_UM_DEGRAU)).isFalse();
    }

    @Test
    void nenhumaCombinacaoLancaExcecao() {
        Random sorte = new Random(SEMENTE);
        List<String> textos = Stream.generate(() -> pedacos(sorte, 1 + sorte.nextInt(9))).limit(CURTAS).toList();

        List<String> quebraram = textos.parallelStream().flatMap(MascaraCombinacoesTests::falha).limit(BASTAM).toList();

        assertThat(quebraram).as("semente %d", SEMENTE).isEmpty();
    }

    private static Stream<String> falha(String texto) {
        try {
            TextoSeguro.de(new TextoCru(texto));
            TextoSeguro.deCaminho(new TextoCru(texto));
            return Stream.empty();
        } catch (RuntimeException erro) {
            return Stream.of(texto + " => " + erro);
        }
    }

    private static String pedacos(Random sorte, int quantos) {
        return IntStream.range(0, quantos).mapToObj(i -> um(sorte, PEDACOS)).collect(Collectors.joining());
    }

    private static <T> T um(Random sorte, List<T> lista) {
        return lista.get(sorte.nextInt(lista.size()));
    }

    /** Um degrau, em que o texto maior segue por outro caminho, só aparece uma vez. O quadrado continua depois dele. */
    private static boolean cresceDemais(Combinacao combinacao) {
        return cresce(combinacao, PEQUENO, VEZES, POUCO) && cresce(combinacao, GRANDE, VEZES, POUCO);
    }

    /**
     * Compara um texto com outro quatro vezes maior. Só é lento se for lento sempre: uma medida alta sozinha pode ser a máquina
     * ocupada ou o Java ainda se aquecendo.
     */
    private static boolean cresce(Combinacao combinacao, int tamanho, double vezes, long pouco) {
        int repeticoes = combinacao.repeticoes(tamanho);
        String pequeno = combinacao.texto(repeticoes);
        String grande = combinacao.texto(4 * repeticoes + combinacao.sobra());
        for (int i = 0; i < TENTATIVAS; i++) {
            long tempo = tempo(grande);
            if (tempo < pouco || tempo < vezes * tempo(pequeno)) {
                return false;
            }
            if (tempo > SEM_RUIDO) {
                return true;
            }
        }
        return true;
    }

    private static long tempo(String texto) {
        long antes = PROCESSADOR.getCurrentThreadCpuTime();
        TextoSeguro.de(new TextoCru(texto));
        return PROCESSADOR.getCurrentThreadCpuTime() - antes;
    }
}
