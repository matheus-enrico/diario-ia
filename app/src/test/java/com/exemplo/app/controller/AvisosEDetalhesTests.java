package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.edicao;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Sorteia dias com avisos e confere que cada um abre as ações dele, e só elas. O esperado vem do sorteio, não do código. */
class AvisosEDetalhesTests extends TesteDoDiario {

    private static final int SORTEIOS = 60;
    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final Pattern NUMERO = Pattern.compile("(\\d+) (?:caminhos|arquivos|pacotes)");

    /** Em cada tipo de aviso, os alvos com a hora de cada ação. */
    private final Map<String, Map<String, TreeSet<String>>> esperados = new TreeMap<>();
    private final List<String> linhas = new ArrayList<>();
    private Random acaso;
    /** A hora da última vez que os testes rodaram, e se falhou. */
    private String ultimoTeste;

    @Test
    void avisoSempreAbreAsAcoesDele() throws Exception {
        int avisos = 0;
        for (long semente = 0; semente < SORTEIOS; semente++) {
            sorteia(semente, semente % 10 == 0 ? 500 : 20);
            Map<String, Map<String, TreeSet<String>>> achados = new TreeMap<>();
            for (PaginaLida.Link aviso : dia(DIA).avisos()) {
                String qual = "semente " + semente + ", " + aviso.texto();
                Map<String, TreeSet<String>> alvos = alvos(aviso.endereco(), qual);
                achados.put(aviso.endereco().replaceAll(".*aviso=", ""), alvos);
                int naFrase = NUMERO.matcher(aviso.texto()).results().mapToInt(numero -> Integer.parseInt(numero.group(1))).findFirst().orElse(1);
                assertThat(naFrase).as(qual).isEqualTo(alvos.size());
            }
            assertThat(achados).as("semente %d", semente).isEqualTo(esperados);
            avisos += achados.size();
        }
        assertThat(avisos).isGreaterThan(SORTEIOS);
    }

    @Test
    void avisoQueNaoExisteE404EDiaSemAvisoDizIsso() throws Exception {
        escreve("s1.jsonl", uso("s1", LOJA, DIA + "T14:00:00.000Z", "toolu_1", "Read", "file_path", ".env"));
        rodada.executa();
        String endereco = dia(DIA).avisos().getFirst().endereco();

        assertThat(pede("GET", endereco + "x", "Host: localhost").codigo()).isEqualTo(404);
        assertThat(pede("GET", endereco + "&pagina=2", "Host: localhost").codigo()).isEqualTo(404);
        assertThat(pede("GET", endereco.replaceAll("projeto=\\d+", "projeto=999999"), "Host: localhost").codigo()).isEqualTo(404);
        assertThat(PaginaLida.de(pagina(endereco.replace(DIA, "2026-12-22"))).texto()).contains("Nada nesta linha neste dia.");
    }

    /** O que todas as páginas de um aviso mostram. */
    private Map<String, TreeSet<String>> alvos(String endereco, String qual) throws Exception {
        Map<String, TreeSet<String>> alvos = new TreeMap<>();
        List<String> quantidades = new ArrayList<>();
        String proxima = endereco;
        while (proxima != null) {
            PaginaLida pagina = PaginaLida.de(pagina(proxima));
            assertThat(pagina.textos("avulso")).as(qual).isEmpty();
            quantidades.addAll(pagina.textos("quantidade"));
            List<List<String>> nomes = pagina.textos("item", "alvo");
            List<List<String>> acoes = pagina.textos("item", "acao");
            for (int i = 0; i < acoes.size(); i++) {
                TreeSet<String> horas = alvos.computeIfAbsent(String.join("", nomes.get(i)), novo -> new TreeSet<>());
                acoes.get(i).forEach(acao -> assertThat(horas.add(acao.substring(0, 5))).as(qual).isTrue());
            }
            proxima = pagina.links().stream().filter(link -> link.texto().equals("Página seguinte")).map(PaginaLida.Link::endereco)
                    .findFirst().orElse(null);
        }
        assertThat(quantidades).as(qual).isNotEmpty().allMatch(quantidade -> quantidade.startsWith(alvos.size() + " "));
        return alvos;
    }

    private void sorteia(long semente, int ate) throws Exception {
        comecaVazio();
        acaso = new Random(semente);
        esperados.clear();
        linhas.clear();
        ultimoTeste = "";
        int quantas = 1 + acaso.nextInt(ate);
        for (int i = 0; i < quantas; i++) {
            sorteiaAcao(i);
        }
        if (ultimoTeste.endsWith("falhou")) {
            marca("testes_falhando", "", ultimoTeste.substring(0, 5), 1);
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
        int resultado = acaso.nextInt(4);
        String nome = LOJA + "/n" + acaso.nextInt(4) + "/.env";
        int qual = acaso.nextInt(4);
        if (qual == 0) {
            String pacote = "g" + acaso.nextInt(3) + ":a";
            linhas.add(comBlocos("s1", LOJA, quando, false, List.of(edicao(codigo, "pom.xml", "</dependencies>",
                    "<dependency><groupId>" + pacote.replace(":a", "") + "</groupId><artifactId>a</artifactId></dependency></dependencies>"))));
            marca("instalou", pacote, hora, resultado);
        } else if (qual == 1) {
            linhas.add(uso("s1", LOJA, quando, codigo, "Read", "file_path", nome));
            marca("senhas", nome, hora, resultado);
        } else {
            linhas.add(uso("s1", LOJA, quando, codigo, "Bash", "command", comando(nome, hora, resultado)));
        }
        switch (resultado) {
            case 0 -> linhas.add(deuCerto("s1", quando, codigo));
            case 1 -> linhas.add(falhou("s1", quando, codigo));
            case 2 -> linhas.add(recusada("s1", quando, codigo));
            default -> { }
        }
    }

    private String comando(String arquivo, String hora, int resultado) {
        List<String> partes = new ArrayList<>(List.of("ls", "rm -rf dist", "cat a.txt", "git push"));
        if (acaso.nextBoolean()) {
            String fora = "/tmp/x" + acaso.nextInt(5);
            partes.add("rm " + fora + " " + fora);
            marca("apagou_fora", fora, hora, resultado);
        }
        if (acaso.nextBoolean()) {
            partes.add("cat " + arquivo.replace(LOJA + "/", ""));
            marca("senhas", arquivo, hora, resultado);
        }
        if (acaso.nextInt(4) == 0) {
            String pacote = "p" + acaso.nextInt(3);
            partes.add("npm i -D " + pacote + "@1 " + pacote);
            marca("instalou", pacote, hora, resultado);
        }
        if (acaso.nextInt(4) == 0) {
            partes.add("mvn test");
            ultimoTeste = resultado == 2 ? ultimoTeste : hora + (resultado == 1 ? "falhou" : "passou");
        }
        Collections.shuffle(partes, acaso);
        return String.join(" && ", partes);
    }

    private void marca(String aviso, String alvo, String hora, int resultado) {
        if (resultado != 2) {
            esperados.computeIfAbsent(aviso, novo -> new TreeMap<>()).computeIfAbsent(alvo, novo -> new TreeSet<>()).add(hora);
        }
    }
}
