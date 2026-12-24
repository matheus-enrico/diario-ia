package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.bloco;
import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.criou;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.mensagem;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.retorno;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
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
            assertThat(acoesNosDetalhes()).as("semente %d", semente).isEqualTo(sorteio.esperado());
            assertThat(acoesNosAvisos()).as("semente %d", semente).isEqualTo(sorteio.avisos);
            assertThat(mensagensGuardadas()).as("semente %d", semente).isEqualTo(sorteio.mensagens);
            for (String texto : sorteio.mensagens.values()) {
                PaginaLida achadas = busca("texto", texto.substring(texto.lastIndexOf(' ') + 1));
                assertThat(achadas.textos("trecho")).as("semente %d", semente)
                        .containsExactly(texto.substring(texto.indexOf(' ') + 1));
                assertThat(achadas.textos("autor")).as("semente %d", semente)
                        .containsExactly(texto.startsWith("ia ") ? "IA" : "Pessoa");
            }
        }
    }

    /** Cada código com o autor e o texto: "m3" e "ia olá única3". */
    private Map<String, String> mensagensGuardadas() {
        Map<String, String> mensagens = new TreeMap<>();
        banco.sql("SELECT codigo, autor || ' ' || texto AS texto FROM mensagem")
                .query(linha -> {
                    mensagens.put(linha.getString("codigo"), linha.getString("texto"));
                });
        return mensagens;
    }

    /** Cada projeto com todas as ações que contam, "/x/a1: 14:30 criou sucesso", e as que não: "fora: 14:30 leu /x/a1 não executada". */
    private Map<String, List<String>> acoesNosDetalhes() throws Exception {
        Map<String, List<String>> acoes = new TreeMap<>();
        for (PaginaLida.Bloco bloco : dia("2026-12-23").blocos()) {
            List<String> doProjeto = acoes.computeIfAbsent(bloco.projeto(), projeto -> new ArrayList<>());
            for (PaginaLida.Link linha : bloco.linhas()) {
                PaginaLida detalhes = PaginaLida.de(pagina(linha.endereco()));
                List<List<String>> alvos = detalhes.textos("item", "alvo");
                List<List<String>> itens = detalhes.textos("item", "acao");
                for (int i = 0; i < itens.size(); i++) {
                    String alvo = String.join("", alvos.get(i));
                    itens.get(i).forEach(acao -> doProjeto.add(alvo + ": " + acao));
                }
            }
            for (PaginaLida.Link fora : bloco.fora()) {
                PaginaLida.de(pagina(fora.endereco())).textos("acao").forEach(acao -> doProjeto.add("fora: " + acao));
            }
            Collections.sort(doProjeto);
        }
        return acoes;
    }

    /** Cada aviso com as ações que ele abre: "projeto-ção1 leu: 14:30 leu /x/.env sucesso". */
    private Map<String, List<String>> acoesNosAvisos() throws Exception {
        Map<String, List<String>> avisos = new TreeMap<>();
        for (PaginaLida.Link aviso : dia("2026-12-23").avisos()) {
            PaginaLida detalhes = PaginaLida.de(pagina(aviso.endereco()));
            List<List<String>> itens = detalhes.textos("item", "acao");
            assertThat(detalhes.textos("quantidade").getFirst()).startsWith(itens.size() + " ");
            List<String> acoes = new ArrayList<>(itens.stream().flatMap(List::stream).toList());
            Collections.sort(acoes);
            String verbo = aviso.texto().replaceAll("^[^:]*: (\\S+).*", "$1");
            avisos.put(aviso.texto().replaceAll(":.*", "") + " " + verbo, acoes);
        }
        return avisos;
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
        private final Map<String, List<String>> esperado = new TreeMap<>();
        private final List<String> mostradas = new ArrayList<>();
        private final Map<String, List<String>> avisos = new TreeMap<>();
        private final List<Tocado> tocados = new ArrayList<>();
        private final Map<String, String> mensagens = new TreeMap<>();
        private int acoes;
        /** O instante e o código, que dizem qual é a última, e depois o que a página mostra. */
        private String ultimoTeste;

        /** O que a sessão tocou e pode virar aviso, conforme o projeto que ela tiver. */
        private record Tocado(String verbo, String projeto, String acao) {
        }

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
            avisos.values().forEach(Collections::sort);
        }

        Map<String, List<String>> esperado() {
            esperado.values().removeIf(List::isEmpty);
            esperado.values().forEach(Collections::sort);
            return esperado;
        }

        /** Escolhe primeiro o projeto certo e depois monta linhas que levem a ele, no meio de outras que enganam. */
        private void sorteiaSessao(String sessao) {
            String projeto = "projeto-ção" + acaso.nextInt(3);
            String pasta = "/home/ana/" + projeto;
            int caso = acaso.nextInt(4);
            mostradas.clear();
            tocados.clear();
            ultimoTeste = null;
            sorteiaMensagens(sessao);
            int dono = 100 + acaso.nextInt(100);
            if (caso == 0) {
                projeto = "pasta desconhecida";
                espalha(daIa(sessao, null, hora(dono), false));
                espalha(daIa(sessao, null, hora(dono + 1), true));
            } else if (caso == 1) {
                espalha(daIa(sessao, null, hora(dono - 1), false));
                espalha(daIa(sessao, pasta, hora(dono), true));
                engana(quantos(), dono + 1, (enganosa, hora) -> daIa(sessao, enganosa, hora, true));
            } else {
                espalha(daIa(sessao, null, hora(dono - 1), false));
                espalha(daIa(sessao, pasta, hora(dono), false));
                engana(quantos(), dono + 1, (enganosa, hora) -> daIa(sessao, enganosa, hora, false));
                engana(quantos(), 0, (enganosa, hora) -> daIa(sessao, enganosa, hora, true));
            }
            esperado.computeIfAbsent(projeto, novo -> new ArrayList<>()).addAll(mostradas);
            if (ultimoTeste != null && ultimoTeste.endsWith(" falha")) {
                tocados.add(new Tocado("terminou", "", ultimoTeste.substring(ultimoTeste.indexOf(' ') + 1)));
            }
            for (Tocado tocado : tocados) {
                boolean apagou = tocado.verbo().equals("apagou");
                if (!apagou || !projeto.equals("pasta desconhecida") && !projeto.equals(tocado.projeto())) {
                    avisos.computeIfAbsent(projeto + " " + tocado.verbo(), novo -> new ArrayList<>()).add(tocado.acao());
                }
            }
        }

        /** Sem pasta: não mudam o projeto da sessão. A última palavra de cada uma não se repete em nenhuma outra. */
        private void sorteiaMensagens(String sessao) {
            for (int i = quantos(); i > 0; i--) {
                String codigo = "m" + mensagens.size();
                boolean daIa = acaso.nextBoolean();
                String texto = "olá, situação única" + mensagens.size();
                mensagens.put(codigo, (daIa ? "ia " : "pessoa ") + texto);
                espalha(mensagem(daIa ? "assistant" : "user", sessao, null, hora(acaso.nextInt(300)), codigo, texto));
            }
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

        /** Uma linha com até três ações quaisquer. O resultado de cada uma, se houver, vai para qualquer lugar. */
        private String daIa(String sessao, String pasta, String hora, boolean subagente) {
            List<String> blocos = new ArrayList<>();
            for (int i = 1 + acaso.nextInt(3); i > 0; i--) {
                blocos.add(sorteiaAcao(sessao, hora, "toolu_" + acoes++));
            }
            return comBlocos(sessao, pasta, hora, subagente, blocos);
        }

        private String sorteiaAcao(String sessao, String hora, String codigo) {
            String nome = "a" + acaso.nextInt(4);
            String quando = hora.substring(11, 16);
            int ferramenta = acaso.nextInt(8);
            String alvo = "projeto-ção" + acaso.nextInt(3);
            String resultado = sorteiaResultado(sessao, hora, codigo, ferramenta == 0);
            boolean executada = !resultado.equals("não executada");
            boolean gravou = resultado.equals("sucesso") || resultado.equals("criou");
            String fim = resultado.equals("criou") ? "sucesso" : resultado;
            String comeco = "fora: " + quando;
            switch (ferramenta) {
                case 0, 1 -> mostradas.add(gravou
                        ? "/x/" + nome + ": " + quando + (resultado.equals("criou") ? " criou " : " alterou ") + fim
                        : comeco + " alterou /x/" + nome + " " + fim);
                case 2 -> mostradas.add(executada ? nome + ".io: " + quando + " acessou site " + fim
                        : comeco + " acessou site " + nome + ".io " + fim);
                case 3 -> mostradas.add((executada ? ": " + quando : comeco) + " outro comando ls " + nome + " " + fim);
                case 5 -> {
                    String acao = " apagou rm /home/ana/" + alvo + "/" + nome + " " + fim;
                    mostradas.add((executada ? ": " + quando : comeco) + acao);
                    if (executada) {
                        tocados.add(new Tocado("apagou", alvo, quando + acao));
                    }
                }
                case 7 -> {
                    mostradas.add((executada ? ": " + quando : comeco) + " rodou testes mvn test " + fim);
                    String teste = hora + codigo + " " + quando + " rodou testes mvn test " + fim;
                    if (executada && (ultimoTeste == null || teste.compareTo(ultimoTeste) > 0)) {
                        ultimoTeste = teste;
                    }
                }
                case 6 -> {
                    if (executada) {
                        tocados.add(new Tocado("leu", "", quando + " leu " + fim));
                    } else {
                        mostradas.add(comeco + " leu /x/" + nome + "/.env " + fim);
                    }
                }
                default -> {
                    if (!executada) {
                        mostradas.add(comeco + " leu /x/" + nome + " " + fim);
                    }
                }
            }
            return switch (ferramenta) {
                case 0 -> bloco(codigo, "Write", "file_path", "/x/" + nome);
                case 1 -> bloco(codigo, "Edit", "file_path", "/x/" + nome);
                case 2 -> bloco(codigo, "WebFetch", "url", "https://" + nome + ".io/" + codigo);
                case 3 -> bloco(codigo, "Bash", "command", "ls " + nome);
                case 5 -> bloco(codigo, "Bash", "command", "rm /home/ana/" + alvo + "/" + nome);
                case 7 -> bloco(codigo, "Bash", "command", "mvn test");
                case 6 -> bloco(codigo, "Read", "file_path", "/x/" + nome + "/.env");
                default -> bloco(codigo, "Read", "file_path", "/x/" + nome);
            };
        }

        /** Devolve o que a página deve dizer. Sem nenhum resultado, "desconhecido". */
        private String sorteiaResultado(String sessao, String hora, String codigo, boolean podeCriar) {
            return switch (acaso.nextInt(6)) {
                case 0 -> espalha(falhou(sessao, hora, codigo), "falha");
                case 1 -> espalha(recusada(sessao, hora, codigo), "não executada");
                case 2 -> espalha(retorno(sessao, hora, codigo, "\"content\":\"ok\"", "{\"backgroundTaskId\":\"b1\"}"),
                        "desconhecido");
                case 3 -> podeCriar ? espalha(criou(sessao, hora, codigo), "criou")
                        : espalha(deuCerto(sessao, hora, codigo), "sucesso");
                case 4 -> espalha(deuCerto(sessao, hora, codigo), "sucesso");
                default -> "desconhecido";
            };
        }

        private String espalha(String linha, String resultado) {
            espalha(linha);
            return resultado;
        }

        private static String hora(int minuto) {
            return COMECO.plusSeconds(60L * minuto).toString();
        }
    }
}
