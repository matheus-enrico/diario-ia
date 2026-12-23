package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Os consertos de tempo anteriores supunham que o texto hostil repete um só pedaço, e que por isso bastava lembrar a última
 * busca para a frente. Aqui os pedaços se alternam: se a suposição voltar, alguma combinação leva o quadrado do tempo.
 */
class MascaraCombinacoesTests {

    private static final long SEMENTE = 7;
    private static final int SORTEADAS = 12_000;
    private static final int CURTAS = 300_000;
    private static final int PEQUENO = 8 * 1024;
    private static final int GRANDE = 4 * PEQUENO;
    /** Quatro vezes o texto leva umas quatro vezes o tempo. Ao quadrado, seriam dezesseis. */
    private static final int VEZES = 9;
    /** Abaixo disso, a medida é só ruído: um texto deste tamanho leva um ou dois milissegundos. */
    private static final long POUCO = 15_000_000;
    private static final int TENTATIVAS = 4;
    private static final int MUITAS = 30;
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

    private record Combinacao(List<String> emVolta, String meio) {

        String texto(int tamanho) {
            return emVolta.getFirst() + meio.repeat(tamanho / meio.length()) + emVolta.getLast();
        }
    }

    @Test
    void combinacaoRepetidaNaoLevaOQuadradoDoTempo() {
        Random sorte = new Random(SEMENTE);
        List<Combinacao> combinacoes = new ArrayList<>();
        // Todos os pares, em todos os lugares, e então combinações maiores, ao acaso. Repetidos, "ab" e "ba" são o mesmo texto.
        for (int i = 0; i < PEDACOS.size(); i++) {
            for (String outro : PEDACOS.subList(i, PEDACOS.size())) {
                String par = PEDACOS.get(i) + outro;
                EM_VOLTA.forEach(emVolta -> combinacoes.add(new Combinacao(emVolta, par)));
            }
        }
        IntStream.range(0, SORTEADAS).forEach(i ->
                combinacoes.add(new Combinacao(um(sorte, EM_VOLTA), pedacos(sorte, 3 + sorte.nextInt(3)))));

        // Com muitas, já se sabe que falhou: medir todas levaria muitos minutos.
        List<Combinacao> suspeitas = combinacoes.parallelStream().unordered().filter(MascaraCombinacoesTests::cresceDemais).limit(MUITAS)
                .toList();

        // Medida de novo sozinha: em paralelo, uma linha atrapalha a outra.
        assertThat(suspeitas.stream().filter(MascaraCombinacoesTests::cresceDemais).limit(BASTAM)).as("semente %d", SEMENTE).isEmpty();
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

    /** Só é lento se for lento sempre: uma medida alta sozinha pode ser a máquina ocupada ou o Java ainda se aquecendo. */
    private static boolean cresceDemais(Combinacao combinacao) {
        String pequeno = combinacao.texto(PEQUENO);
        String grande = combinacao.texto(GRANDE);
        for (int i = 0; i < TENTATIVAS; i++) {
            long tempo = tempo(grande);
            if (tempo < POUCO || tempo < VEZES * tempo(pequeno)) {
                return false;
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
