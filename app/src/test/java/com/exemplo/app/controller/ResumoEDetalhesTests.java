package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.criou;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Sorteia dias inteiros e confere que o resumo e os detalhes contam a mesma coisa. O esperado vem do sorteio, não do código. */
class ResumoEDetalhesTests extends TesteDoDiario {

    private static final int SORTEIOS = 80;
    private static final int POR_PAGINA = 100;
    private static final int RECUSADA = 3;
    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final List<String> ORDEM = List.of("arquivos", "testes", "apagou", "instalou", "compilou", "sites", "outros");
    private static final Map<String, String> COMANDOS = Map.of("testes", "mvn test", "apagou", "rm -rf x", "instalou", "npm install",
            "compilou", "make");
    private static final Pattern NUMERO = Pattern.compile("\\d+");

    /** Em cada linha, as ações de cada arquivo, site ou, nas outras, de cada ação: as que contam e as que não. */
    private final Map<String, Map<String, Set<String>>> contadas = new HashMap<>();
    private final Map<String, Map<String, Set<String>>> deFora = new HashMap<>();
    private final List<String> linhas = new ArrayList<>();
    private Random acaso;

    @Test
    void resumoEDetalhesSempreBatem() throws Exception {
        int comMais = 0;
        for (long semente = 0; semente < SORTEIOS; semente++) {
            sorteia(semente, semente % 10 == 0 ? 400 : 40);

            PaginaLida dia = dia(DIA);
            Set<String> todasDeFora = new TreeSet<>();
            deFora.values().forEach(linha -> todasDeFora.addAll(horas(linha)));
            List<String> esperadas = ORDEM.stream().filter(contadas::containsKey).toList();
            if (esperadas.isEmpty() && todasDeFora.isEmpty()) {
                assertThat(dia.blocos()).as("semente %d", semente).isEmpty();
                continue;
            }
            PaginaLida.Bloco bloco = dia.blocos().getFirst();
            assertThat(bloco.linhas().stream().map(ResumoEDetalhesTests::codigo)).as("semente %d", semente).isEqualTo(esperadas);
            assertThat(bloco.frases()).as("semente %d", semente).hasSize(Math.min(esperadas.size(), 5));
            assertThat(bloco.frases().stream().anyMatch(frase -> frase.startsWith("E mais: "))).isEqualTo(esperadas.size() > 5);
            comMais += esperadas.size() > 5 ? 1 : 0;
            for (PaginaLida.Link linha : bloco.linhas()) {
                confere(linha, "semente " + semente + ", " + linha.texto());
            }
            assertThat(bloco.fora()).as("semente %d", semente).hasSize(todasDeFora.isEmpty() ? 0 : 1);
            if (!todasDeFora.isEmpty()) {
                assertThat(todas(bloco.fora().getFirst().endereco(), "avulso"))
                        .as("semente %d", semente).containsExactlyInAnyOrderElementsOf(todasDeFora);
            }
        }
        assertThat(comMais).isGreaterThan(SORTEIOS / 4);
    }

    private void confere(PaginaLida.Link linha, String qual) throws Exception {
        Map<String, Set<String>> esperado = contadas.get(codigo(linha));
        int naFrase = NUMERO.matcher(linha.texto().replaceAll(":.*", "")).results().mapToInt(numero -> Integer.parseInt(numero.group())).sum();
        assertThat(linha.texto().startsWith("Acessou o site") ? 1 : naFrase).as(qual).isEqualTo(esperado.size());
        assertThat(PaginaLida.de(pagina(linha.endereco())).textos("quantidade").getFirst()).as(qual).startsWith(esperado.size() + " ");
        List<String> acoes = new ArrayList<>();
        esperado.values().forEach(acoes::addAll);
        assertThat(todas(linha.endereco(), "item")).as(qual).containsExactlyInAnyOrderElementsOf(acoes);
        assertThat(todas(linha.endereco(), "avulso")).as(qual)
                .containsExactlyInAnyOrderElementsOf(horas(deFora.getOrDefault(codigo(linha), Map.of())));
    }

    /** A hora de cada ação que está em elementos de uma classe, em todas as páginas de uma linha. */
    private List<String> todas(String endereco, String classe) throws Exception {
        List<String> horas = new ArrayList<>();
        String proxima = endereco;
        while (proxima != null) {
            PaginaLida pagina = PaginaLida.de(pagina(proxima));
            assertThat(pagina.textos("acao").size()).isLessThanOrEqualTo(POR_PAGINA);
            pagina.textos(classe, "acao").forEach(item -> item.forEach(acao -> horas.add(acao.substring(0, 5))));
            proxima = pagina.links().stream().filter(link -> link.texto().equals("Página seguinte")).map(PaginaLida.Link::endereco)
                    .findFirst().orElse(null);
        }
        return horas;
    }

    private void sorteia(long semente, int ate) throws Exception {
        comecaVazio();
        acaso = new Random(semente);
        contadas.clear();
        deFora.clear();
        linhas.clear();
        int quantas = 1 + acaso.nextInt(ate);
        for (int i = 0; i < quantas; i++) {
            sorteiaAcao(i);
        }
        Collections.shuffle(linhas, acaso);
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
    }

    private void sorteiaAcao(int numero) {
        // Um minuto para cada ação: a hora que a página mostra diz qual é.
        String hora = "%02d:%02d".formatted(numero / 60, numero % 60);
        String quando = DIA + "T" + hora + ":00.000Z";
        String codigo = "toolu_" + numero;
        String nome = "n" + acaso.nextInt(5);
        int resultado = acaso.nextInt(4);
        boolean cria = false;
        switch (acaso.nextInt(6)) {
            case 0 -> {
                cria = acaso.nextBoolean();
                linhas.add(uso("s1", LOJA, quando, codigo, cria ? "Write" : "Edit", "file_path", LOJA + "/" + nome));
                marca(resultado == 0 ? contadas : deFora, "arquivos", nome, hora);
            }
            case 1 -> {
                linhas.add(uso("s1", LOJA, quando, codigo, "WebFetch", "url", "https://" + nome + ".io/" + numero));
                marca(resultado == RECUSADA ? deFora : contadas, "sites", nome, hora);
            }
            case 2 -> {
                linhas.add(uso("s1", LOJA, quando, codigo, "Read", "file_path", LOJA + "/" + nome));
                if (resultado == RECUSADA) {
                    marca(deFora, "arquivos", nome, hora);
                }
            }
            default -> linhas.add(uso("s1", LOJA, quando, codigo, "Bash", "command",
                    sorteiaComando(resultado == RECUSADA ? deFora : contadas, hora)));
        }
        switch (resultado) {
            case 0 -> linhas.add(cria ? criou("s1", quando, codigo) : deuCerto("s1", quando, codigo));
            case 1 -> linhas.add(falhou("s1", quando, codigo));
            case RECUSADA -> linhas.add(recusada("s1", quando, codigo));
            default -> { }
        }
    }

    /** Vários comandos numa ação só, às vezes com mais de um site e com o mesmo site duas vezes. */
    private String sorteiaComando(Map<String, Map<String, Set<String>>> onde, String hora) {
        List<String> partes = new ArrayList<>(List.of("ls"));
        COMANDOS.forEach((linha, comando) -> {
            if (acaso.nextInt(4) == 0) {
                partes.add(comando);
                marca(onde, linha, hora, hora);
            }
        });
        for (int i = 0; i < 5; i++) {
            if (acaso.nextInt(8) == 0) {
                partes.add("curl https://n" + i + ".io https://N" + i + ".io/outra");
                marca(onde, "sites", "n" + i, hora);
            }
        }
        if (partes.size() == 1) {
            marca(onde, "outros", hora, hora);
        }
        return String.join(" && ", partes);
    }

    private static void marca(Map<String, Map<String, Set<String>>> onde, String linha, String unidade, String hora) {
        onde.computeIfAbsent(linha, nova -> new HashMap<>()).computeIfAbsent(unidade, nova -> new TreeSet<>()).add(hora);
    }

    private static Set<String> horas(Map<String, Set<String>> porUnidade) {
        return porUnidade.values().stream().flatMap(Set::stream).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String codigo(PaginaLida.Link linha) {
        return linha.endereco().replaceAll(".*linha=", "");
    }
}
