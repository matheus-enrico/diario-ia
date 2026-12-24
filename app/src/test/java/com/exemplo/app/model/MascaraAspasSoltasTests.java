package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Se há um segredo depende só do que está em volta dele. Repete a tabela e o sorteio com aspas que não são do terminal antes e
 * depois: o segredo continua sumindo, e o texto comum continua igual.
 */
class MascaraAspasSoltasTests {

    private static final int SORTEIOS = 60_000;
    private static final long SEMENTE = 7;
    private static final List<String> ANTES = List.of("# don't commit\n", "# Let's go; ", "# 5\" de tela\n", "echo $'it\\'s'; ",
            "echo it's ok && ", "# copo d'água\n", "# dogs' toys\n", "# tela de 5' e 6\"\n");
    /** Esta abre aspas que não fecham: com segredo some tudo, e no texto comum não há garantia. */
    private static final String NAO_FECHA = "# the '90s\n";
    private static final List<String> DEPOIS = List.of("", " # don't commit", "\n# Let's go", "\n# 5\" de tela", "; echo $'it\\'s'",
            " && echo it's ok");
    private static final List<String> PONTUACAO = List.of("&", ".", ",", ";", ">", ":", ")", "]");

    private final Queue<String> falhas = new ConcurrentLinkedQueue<>();

    @Test
    void segredoDaTabelaSomeComAspasSoltasEmVolta() {
        List<String[]> casos = new ArrayList<>();
        MascaraTabelaTests tabela = new MascaraTabelaTests();
        tabela.aCadaCaso = (texto, segredo) -> casos.add(new String[] {texto, segredo});
        tabela.nosCasosSimplesSoOValorSai();
        tabela.nosCasosDificeisOTextoInteiroSome();

        IntStream.range(0, casos.size()).parallel().forEach(i -> {
            String texto = casos.get(i)[0];
            String segredo = casos.get(i)[1];
            Random acaso = new Random(SEMENTE + i);
            semSobra(comSegredoEmVolta(acaso, texto.replace("§", segredo)), segredo);
            // Entre aspas, a pontuação da ponta também é do segredo.
            String pontuacao = um(acaso, PONTUACAO);
            for (String valor : List.of(pontuacao + "§", "§" + pontuacao)) {
                String comPontuacao = texto.replace("\"§\"", '"' + valor + '"').replace("'§'", "'" + valor + "'");
                semSobra(comSegredoEmVolta(acaso, comPontuacao.replace("§", segredo)), segredo);
            }
        });
        mostraFalhas();
    }

    @Test
    void segredoSorteadoSomeComAspasSoltasEmVolta() {
        sorteia(MascaraSorteioTests::dificil, true);
        sorteia(acaso -> MascaraSorteioTests.simples(acaso).cru(), true);
        mostraFalhas();
    }

    @Test
    void textoComumNaoMudaComAspasSoltasEmVolta() {
        sorteia(MascaraSorteioTests::comum, false);
        mostraFalhas();
    }

    /** Os outros textos comuns desta suíte, menos os que têm "a:b" no "-u" de outro programa: com aspas soltas, podem ser do curl. */
    @Test
    void textoComumDosOutrosTestesNaoMudaComAspasSoltasEmVolta() throws NoSuchMethodException {
        List<String> comuns = new ArrayList<>();
        comuns.addAll(exemplos(MascaraTests.class, "textoComumNaoMuda"));
        comuns.addAll(exemplos(MascaraCurlTests.class, "opcaoDeOutroComandoNaoMuda"));
        comuns.addAll(exemplos(MascaraDeclaracoesTests.class, "nomeSemValorNaoEscondeNada"));
        comuns.removeIf(texto -> texto.contains("-u a:b") || texto.contains("-u ana:dev"));
        // Depois de "senha:", o que vem na linha de baixo pode ser o valor.
        comuns.removeIf(texto -> texto.matches(".*[:=][*\\s⏎]*"));
        for (String comum : comuns) {
            for (String antes : ANTES) {
                for (String depois : DEPOIS) {
                    igual(antes + comum.replace("⏎", "\n") + depois);
                }
            }
        }
        mostraFalhas();
    }

    /** No exemplo, V é o segredo, e o ⏎, a quebra de linha. */
    @ParameterizedTest
    @ValueSource(strings = {"curl -d $'it\\'s; x' -d 'don'\\''t' -u ana:V x", "x --token abc\\\":V", "x --token V\\\":", "x --token V\":",
            "sh -c 'PASSWORD='\\''.V'\\'' ls'", "sh -c \"# don't⏎PASSWORD='.V' ls\"", "# don't⏎PASSWORD=\"\"'.V'",
            "# 'tis⏎PASSWORD='&V'", "# 'tis⏎curl -u '&:V' x", "# don't⏎curl -u $(cat u):V x", "# don't⏎curl -u \"it's:V\" x"})
    void leituraErradaDasAspasNaoDeixaOSegredoAVista(String forma) {
        semSobra(forma.replace("⏎", "\n").replace("V", "Inventado" + "91abc"), "Inventado" + "91abc");
        mostraFalhas();
    }

    @ParameterizedTest
    @ValueSource(strings = {"echo \"pwd: $(pwd)\"", "echo \"PWD=$PWD\"", "echo \"PWD=${PWD}\" && ls", "PWD=$(pwd) make", "echo 'pwd: '`pwd`",
            "sh -c \"echo \\\"pwd: $(pwd)\\\"\"", "echo it's ok; read -p \"Senha: \" X", "echo it's ok; print(f'Token: ')"})
    void textoComumComAspasOuPastaAtualNaoMuda(String texto) {
        igual(texto);
        mostraFalhas();
    }

    private static List<String> exemplos(Class<?> classe, String teste) throws NoSuchMethodException {
        return Arrays.asList(classe.getDeclaredMethod(teste, String.class).getAnnotation(ValueSource.class).strings());
    }

    private void sorteia(Function<Random, String> texto, boolean temSegredo) {
        IntStream.range(0, SORTEIOS).parallel().forEach(i -> {
            Random acaso = new Random(SEMENTE * SORTEIOS + i);
            String cru = temSegredo ? comSegredoEmVolta(acaso, texto.apply(acaso)) : emVolta(acaso, texto.apply(acaso));
            if (!temSegredo) {
                igual(cru);
            } else if (MascaraSorteioTests.sobrou(esconde(cru))) {
                falhas.add(cru + " -> " + esconde(cru));
            }
        });
    }

    private void semSobra(String cru, String segredo) {
        String limpo = esconde(cru);
        if (limpo.contains(segredo)) {
            falhas.add(cru + " -> " + limpo);
        }
    }

    private void igual(String cru) {
        String limpo = esconde(cru);
        if (!limpo.equals(cru)) {
            falhas.add(cru + " -> " + limpo);
        }
    }

    private void mostraFalhas() {
        assertThat(falhas.stream().sorted(Comparator.comparing(String::length)).limit(25)).as("%d falhas", falhas.size()).isEmpty();
    }

    private static String emVolta(Random acaso, String texto) {
        return um(acaso, ANTES) + texto + um(acaso, DEPOIS);
    }

    private static String comSegredoEmVolta(Random acaso, String texto) {
        return acaso.nextInt(8) == 0 ? NAO_FECHA + texto + um(acaso, DEPOIS) : emVolta(acaso, texto);
    }

    private static String um(Random acaso, List<String> opcoes) {
        return opcoes.get(acaso.nextInt(opcoes.size()));
    }

    private static String esconde(String texto) {
        return TextoSeguro.de(new TextoCru(texto)).valor();
    }
}
