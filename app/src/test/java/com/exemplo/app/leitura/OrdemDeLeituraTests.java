package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.acoesDeSubagente;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import org.junit.jupiter.api.Test;

/** Sorteia sessões, onde cada linha é gravada e quando cada pedaço é lido. O esperado vem do sorteio. */
class OrdemDeLeituraTests extends TesteDoDiario {

    private static final int SORTEIOS = 300;
    private static final Instant COMECO = Instant.parse("2026-12-23T00:00:00Z");

    @Test
    void qualquerOrdemDeLeituraDaOMesmoDiario() throws Exception {
        for (long semente = 0; semente < SORTEIOS; semente++) {
            comecaVazio();
            Sorteio sorteio = new Sorteio(new Random(semente));
            leEmPedacos(sorteio);
            assertThat(totaisNaPagina()).as("semente %d", semente).isEqualTo(sorteio.esperado);
        }
    }

    private Map<String, String> totaisNaPagina() throws Exception {
        Map<String, String> totais = new TreeMap<>();
        for (String projeto : projetosNaPagina()) {
            int corte = projeto.lastIndexOf(' ', projeto.lastIndexOf(' ') - 1);
            totais.put(projeto.substring(0, corte), projeto.substring(corte + 1));
        }
        return totais;
    }

    /** Em cada rodada, cada arquivo cresce até um ponto qualquer, até no meio de uma linha ou de uma letra. */
    private void leEmPedacos(Sorteio sorteio) throws IOException {
        Random acaso = sorteio.acaso;
        int rodadas = 1 + acaso.nextInt(4);
        int[] escritos = new int[sorteio.arquivos.size()];
        for (int i = 1; i <= rodadas; i++) {
            for (int a = 0; a < escritos.length; a++) {
                byte[] inteiro = (String.join("\n", sorteio.arquivos.get(a)) + "\n").getBytes(StandardCharsets.UTF_8);
                escritos[a] = i == rodadas ? inteiro.length
                        : escritos[a] + acaso.nextInt(inteiro.length - escritos[a] + 1);
                if (escritos[a] > 0) {
                    Path arquivo = ENTRADA.resolve("arquivo" + a + ".jsonl");
                    Files.write(arquivo, Arrays.copyOf(inteiro, escritos[a]));
                    Files.setLastModifiedTime(arquivo, FileTime.from(COMECO.plusSeconds(acaso.nextInt(1000))));
                }
            }
            rodada.executa();
        }
    }

    private static final class Sorteio {

        private final Random acaso;
        private final List<List<String>> arquivos = new ArrayList<>();
        private final Map<String, Integer> acoesPorProjeto = new TreeMap<>();
        private final Map<String, String> esperado = new TreeMap<>();
        private int acoes;

        Sorteio(Random acaso) {
            this.acaso = acaso;
            int quantos = 1 + acaso.nextInt(5);
            for (int i = 0; i < quantos; i++) {
                arquivos.add(new ArrayList<>());
            }
            int sessoes = 1 + acaso.nextInt(5);
            for (int i = 0; i < sessoes; i++) {
                sorteiaSessao("sessao" + i);
            }
            arquivos.forEach(linhas -> Collections.shuffle(linhas, acaso));
            arquivos.removeIf(List::isEmpty);
            acoesPorProjeto.forEach((projeto, total) ->
                    esperado.put(projeto, total == 1 ? "1 ação" : total + " ações"));
        }

        /** Escolhe primeiro o projeto certo e depois monta linhas que levem a ele, no meio de outras que enganam. */
        private void sorteiaSessao(String sessao) {
            String projeto = "projeto-ção" + acaso.nextInt(3);
            String pasta = "/home/ana/" + projeto;
            int caso = acaso.nextInt(4);
            int antes = acoes;
            int dono = 100 + acaso.nextInt(100);
            if (caso == 0) {
                projeto = "pasta desconhecida";
                espalha(acoes(sessao, null, hora(dono), codigos()));
                espalha(acoesDeSubagente(sessao, null, hora(dono + 1), codigos()));
            } else if (caso == 1) {
                espalha(acoes(sessao, null, hora(dono - 1), codigos()));
                espalha(acoesDeSubagente(sessao, pasta, hora(dono), codigos()));
                engana(quantos(), dono + 1, (enganosa, hora) -> acoesDeSubagente(sessao, enganosa, hora, codigos()));
            } else {
                espalha(acoes(sessao, null, hora(dono - 1), codigos()));
                espalha(acoes(sessao, pasta, hora(dono), codigos()));
                engana(quantos(), dono + 1, (enganosa, hora) -> acoes(sessao, enganosa, hora, codigos()));
                engana(quantos(), 0, (enganosa, hora) -> acoesDeSubagente(sessao, enganosa, hora, codigos()));
            }
            acoesPorProjeto.merge(projeto, acoes - antes, Integer::sum);
        }

        private int quantos() {
            return acaso.nextInt(4);
        }

        private void engana(int vezes, int aPartirDe, BinaryOperator<String> linha) {
            for (int i = 0; i < vezes; i++) {
                espalha(linha.apply("/home/ana/projeto-ção" + acaso.nextInt(3), hora(aPartirDe + acaso.nextInt(300))));
            }
        }

        /** Põe a linha em um arquivo e, às vezes, cópias dela em qualquer um. */
        private void espalha(String linha) {
            do {
                arquivos.get(acaso.nextInt(arquivos.size())).add(linha);
            } while (acaso.nextInt(3) == 0);
            if (acaso.nextInt(5) == 0) {
                arquivos.get(acaso.nextInt(arquivos.size())).add(linha.substring(0, linha.length() / 2));
            }
        }

        private String[] codigos() {
            String[] codigos = new String[1 + acaso.nextInt(3)];
            for (int i = 0; i < codigos.length; i++) {
                codigos[i] = "toolu_" + acoes++;
            }
            return codigos;
        }

        private static String hora(int minuto) {
            return COMECO.plusSeconds(60L * minuto).toString();
        }
    }
}
