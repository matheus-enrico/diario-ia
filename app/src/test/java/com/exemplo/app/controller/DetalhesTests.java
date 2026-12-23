package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.criou;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.retorno;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O que abre ao clicar numa linha do resumo. */
class DetalhesTests extends TesteDoDiario {

    private static final int SORTEIOS = 60;
    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";

    @Test
    void comandosSaemEmOrdemDeHorarioComHoraTipoComandoEResultado() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, hora("15:00"), "toolu_3", "Task", "prompt", "Ache o token"),
                uso("s1", LOJA, hora("14:30"), "toolu_1", "Bash", "command", "mysql --password ana /home/ana"),
                uso("s1", LOJA, hora("14:45"), "toolu_2", "Bash", "command", "npm start"),
                uso("s1", LOJA, hora("16:00"), "toolu_4", "Bash", "command", "sleep 100"),
                deuCerto("s1", hora("14:31"), "toolu_1"),
                falhou("s1", hora("14:46"), "toolu_2"),
                retorno("s1", hora("16:01"), "toolu_4", "\"content\":\"ok\"", "{\"backgroundTaskId\":\"b1\"}"));
        rodada.executa();

        PaginaLida pagina = detalhes("loja-api", "Rodou 4 outros comandos");

        assertThat(pagina.textos("quantidade")).containsExactly("4 ações");
        assertThat(pagina.textos("acao")).containsExactly(
                "14:30 outro comando mysql --password [OCULTO] /home/ana sucesso",
                "14:45 outro comando npm start falha",
                "15:00 outro comando Task desconhecido",
                "16:00 outro comando sleep 100 desconhecido");
        assertThat(pagina.texto()).contains("loja-api", LOJA, "23 de dezembro de 2026", "Rodou 4 outros comandos");
        assertThat(pagina.links()).extracting(PaginaLida.Link::endereco).contains("/?dia=" + DIA);
    }

    @Test
    void aOrdemEADoHorarioENaoADoCodigoDaAcao() throws Exception {
        escreve("s1.jsonl", uso("s1", LOJA, hora("15:00"), "toolu_a", "Bash", "command", "depois"),
                uso("s1", LOJA, hora("14:00"), "toolu_b", "Bash", "command", "antes"));
        rodada.executa();

        assertThat(detalhes("loja-api", "Rodou 2 outros comandos").textos("detalhe")).containsExactly("antes", "depois");
    }

    @Test
    void arquivosSaemAgrupadosComTodasAsAcoesQueContam() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, hora("14:00"), "toolu_1", "Write", "file_path", LOJA + "/b.txt"), criou("s1", hora("14:00"), "toolu_1"),
                uso("s1", LOJA, hora("14:01"), "toolu_2", "Edit", "file_path", LOJA + "/a.txt"), deuCerto("s1", hora("14:01"), "toolu_2"),
                uso("s1", LOJA, hora("14:02"), "toolu_3", "Edit", "file_path", "b.txt"), deuCerto("s1", hora("14:02"), "toolu_3"),
                uso("s1", LOJA, hora("14:03"), "toolu_4", "Edit", "file_path", LOJA + "/c.txt"), falhou("s1", hora("14:03"), "toolu_4"),
                uso("s1", LOJA, hora("14:04"), "toolu_5", "Read", "file_path", LOJA + "/d.txt"), deuCerto("s1", hora("14:04"), "toolu_5"));
        rodada.executa();

        PaginaLida pagina = detalhes("loja-api", "Criou 1 arquivo e alterou 1");

        assertThat(pagina.textos("quantidade")).containsExactly("2 arquivos");
        assertThat(pagina.textos("item", "alvo")).containsExactly(List.of(LOJA + "/b.txt"), List.of(LOJA + "/a.txt"));
        assertThat(pagina.textos("item", "acao")).containsExactly(
                List.of("14:00 criou sucesso", "14:02 alterou sucesso"), List.of("14:01 alterou sucesso"));
    }

    /** O texto some, mas a ação não: a linha, a conta e o resultado saem do valor cru. */
    @Test
    void acaoEscondidaPorInteiroContinuaNaLinhaCertaComResultado() throws Exception {
        String senha = "Inventado" + "91abc";
        escreve("s1.jsonl",
                uso("s1", LOJA, hora("14:00"), "toolu_1", "Bash", "command", "echo '{\"password\": \"" + senha + "\"}' > a.json"),
                falhou("s1", hora("14:01"), "toolu_1"),
                uso("s1", LOJA, hora("14:02"), "toolu_2", "Edit", "file_path", LOJA + "/a/senha='" + senha + "'x"),
                deuCerto("s1", hora("14:02"), "toolu_2"),
                uso("s1", LOJA, hora("14:03"), "toolu_3", "Edit", "file_path", LOJA + "/b/senha='" + senha + "'x"),
                deuCerto("s1", hora("14:03"), "toolu_3"));
        rodada.executa();

        assertThat(detalhes("loja-api", "Rodou 1 outro comando").textos("acao"))
                .containsExactly("14:00 outro comando [OCULTO] falha");
        PaginaLida arquivos = detalhes("loja-api", "Alterou 2 arquivos");
        assertThat(arquivos.textos("quantidade")).containsExactly("2 arquivos");
        assertThat(arquivos.textos("item", "alvo")).containsExactly(List.of("[OCULTO]"), List.of("[OCULTO]"));
    }

    @Test
    void sitesSaemAgrupadosESoComOEnderecoDoSite() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, hora("14:00"), "toolu_1", "WebFetch", "url", "https://Spring.io/projects?chave=particular"),
                uso("s1", LOJA, hora("14:01"), "toolu_2", "WebFetch", "url", "https://a.io:8443/particular"),
                uso("s1", LOJA, hora("14:02"), "toolu_3", "WebFetch", "url", "https://spring.io/outra"));
        rodada.executa();

        PaginaLida pagina = detalhes("loja-api", "Acessou 2 sites: spring.io, a.io");

        assertThat(pagina.textos("quantidade")).containsExactly("2 sites");
        assertThat(pagina.textos("item", "alvo")).containsExactly(List.of("spring.io"), List.of("a.io"));
        assertThat(pagina.textos("item", "acao").getFirst())
                .containsExactly("14:00 acessou site desconhecido", "14:02 acessou site desconhecido");
        assertThat(pagina.texto()).doesNotContain("particular", "projects", "8443");
    }

    @Test
    void aHoraEADoComputador() throws Exception {
        relogio.marca(relogio.instant(), java.time.ZoneId.of("America/Sao_Paulo"));
        escreve("s1.jsonl", uso("s1", LOJA, hora("14:30"), "toolu_1", "Bash", "command", "ls"));
        rodada.executa();

        assertThat(detalhes("loja-api", "Rodou 1 outro comando").textos("acao"))
                .containsExactly("11:30 outro comando ls desconhecido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"projeto=999999&linha=outros", "projeto=abc&linha=outros", "projeto=&linha=outros", "linha=outros",
            "projeto=-1&linha=outros", "projeto=99999999999999999999&linha=outros"})
    void projetoQueNaoExisteRecebe404ComPaginaPropria(String consulta) throws Exception {
        Resposta resposta = pede("GET", "/detalhes?dia=" + DIA + "&" + consulta, "Host: localhost", "Accept: application/json");

        assertThat(resposta.codigo()).isEqualTo(404);
        assertThat(resposta.corpo()).contains("<h1>Projeto não encontrado</h1>", "href=\"/\"").doesNotContain("abc", "9999");
    }

    @ParameterizedTest
    @ValueSource(strings = {"projeto=1&linha=inventada", "projeto=1&linha=OUTROS", "projeto=1&linha=", "projeto=1"})
    void linhaQueNaoExisteRecebe404(String consulta) throws Exception {
        Resposta resposta = pede("GET", "/detalhes?dia=" + DIA + "&" + consulta, "Host: localhost");

        assertThat(resposta.codigo()).isEqualTo(404);
        assertThat(resposta.corpo()).contains("<h1>Página não encontrada</h1>").doesNotContain("inventada");
    }

    @Test
    void semDataRecebe400ELinhaSemNadaNoDiaDizIsso() throws Exception {
        assertThat(pede("GET", "/detalhes?projeto=1&linha=outros", "Host: localhost").codigo()).isEqualTo(400);

        PaginaLida vazia = PaginaLida.de(pagina("/detalhes?dia=" + DIA + "&projeto="
                + banco.sql("SELECT id FROM projeto WHERE pasta = ''").query(Long.class).single() + "&linha=outros"));
        assertThat(vazia.texto()).contains("pasta desconhecida", "Nada nesta linha neste dia.");
    }

    @Test
    void oDetalheNuncaViraHtml() throws Exception {
        String hostil = "<script>alert(1)</script> [[${7*7}]] & \"x\"";
        escreve("s1.jsonl", uso("s1", LOJA, hora("14:30"), "toolu_1", "Bash", "command", hostil),
                uso("s1", LOJA, hora("14:31"), "toolu_2", "WebFetch", "url", "https://<b>x</b>/"),
                uso("s1", LOJA, hora("14:32"), "toolu_3", "Edit", "file_path", LOJA + "/<b>x"), deuCerto("s1", hora("14:33"), "toolu_3"));
        rodada.executa();

        assertThat(detalhes("loja-api", "Rodou 1 outro comando").textos("detalhe")).containsExactly(hostil);
        assertThat(paginas()).allSatisfy(pagina -> assertThat(pagina).doesNotContain("<script", "<b>"));
    }

    /** Sorteia um dia, com o mesmo arquivo e o mesmo site em várias ações. O esperado vem do sorteio, não do código. */
    @Test
    void resumoEDetalhesSempreBatem() throws Exception {
        for (long semente = 0; semente < SORTEIOS; semente++) {
            comecaVazio();
            Random acaso = new Random(semente);
            Set<String> criados = new TreeSet<>();
            Set<String> gravados = new TreeSet<>();
            Set<String> sites = new TreeSet<>();
            Map<String, Integer> acoesPorLinha = new TreeMap<>(Map.of("arquivos", 0, "sites", 0, "outros", 0));
            List<String> linhas = new ArrayList<>();
            for (int i = 0; i < 1 + acaso.nextInt(40); i++) {
                String quando = hora("1%d:%02d".formatted(acaso.nextInt(10), acaso.nextInt(60)));
                String nome = "n" + acaso.nextInt(5);
                int resultado = acaso.nextInt(4);
                boolean executada = resultado != 3;
                String codigo = "toolu_" + i;
                boolean criou = false;
                switch (acaso.nextInt(4)) {
                    case 0 -> {
                        criou = acaso.nextBoolean();
                        linhas.add(uso("s1", LOJA, quando, codigo, criou ? "Write" : "Edit", "file_path", LOJA + "/" + nome));
                        if (resultado == 0) {
                            gravados.add(nome);
                            acoesPorLinha.merge("arquivos", 1, Integer::sum);
                        }
                        if (resultado == 0 && criou) {
                            criados.add(nome);
                        }
                    }
                    case 1 -> {
                        linhas.add(uso("s1", LOJA, quando, codigo, "WebFetch", "url", "https://" + nome + ".io/" + i));
                        if (executada) {
                            sites.add(nome);
                            acoesPorLinha.merge("sites", 1, Integer::sum);
                        }
                    }
                    case 2 -> {
                        linhas.add(uso("s1", LOJA, quando, codigo, "Bash", "command", "ls " + nome));
                        if (executada) {
                            acoesPorLinha.merge("outros", 1, Integer::sum);
                        }
                    }
                    default -> linhas.add(uso("s1", LOJA, quando, codigo, "Read", "file_path", LOJA + "/" + nome));
                }
                switch (resultado) {
                    case 0 -> linhas.add(criou ? criou("s1", quando, codigo) : deuCerto("s1", quando, codigo));
                    case 1 -> linhas.add(falhou("s1", quando, codigo));
                    case 3 -> linhas.add(recusada("s1", quando, codigo));
                    default -> { }
                }
            }
            Collections.shuffle(linhas, acaso);
            escreve("s1.jsonl", linhas.toArray(String[]::new));
            rodada.executa();

            Map<String, String> esperado = new TreeMap<>();
            if (!gravados.isEmpty()) {
                esperado.put("arquivos", gravados.size() + " " + acoesPorLinha.get("arquivos"));
            }
            if (!sites.isEmpty()) {
                esperado.put("sites", sites.size() + " " + acoesPorLinha.get("sites"));
            }
            if (acoesPorLinha.get("outros") > 0) {
                esperado.put("outros", acoesPorLinha.get("outros") + " " + acoesPorLinha.get("outros"));
            }
            assertThat(linhasDoDia(criados.size())).as("semente %d", semente).isEqualTo(esperado);
        }
    }

    /** Para cada linha, a quantidade dita na frase, que tem de ser a do topo e a dos itens, e quantas ações há neles. */
    private Map<String, String> linhasDoDia(int criados) throws Exception {
        Map<String, String> linhas = new TreeMap<>();
        for (PaginaLida.Bloco bloco : dia(DIA).blocos()) {
            for (PaginaLida.Link linha : bloco.linhas()) {
                PaginaLida pagina = PaginaLida.de(pagina(linha.endereco()));
                String tipo = linha.endereco().replaceAll(".*linha=", "");
                int naFrase = java.util.regex.Pattern.compile("\\d+").matcher(linha.texto().replaceAll(":.*", "")).results()
                        .mapToInt(numero -> Integer.parseInt(numero.group())).sum();
                int quantos = linha.texto().startsWith("Acessou o site") ? 1 : naFrase;
                if (tipo.equals("arquivos") && criados > 0) {
                    assertThat(linha.texto()).startsWith("Criou " + criados + " arquivo");
                }
                assertThat(pagina.textos("quantidade").getFirst()).startsWith(quantos + " ");
                assertThat(tipo.equals("outros") ? pagina.textos("acao") : pagina.textos("item")).hasSize(quantos);
                linhas.put(tipo, quantos + " " + pagina.textos("acao").size());
            }
        }
        return linhas;
    }

    private PaginaLida detalhes(String projeto, String frase) throws Exception {
        PaginaLida.Bloco bloco = dia(DIA).blocos().stream().filter(b -> b.projeto().equals(projeto)).findFirst().orElseThrow();
        assertThat(bloco.frases()).contains(frase);
        return PaginaLida.de(pagina(bloco.linhas().stream().filter(l -> l.texto().equals(frase)).findFirst().orElseThrow().endereco()));
    }

    private static String hora(String hora) {
        return DIA + "T" + hora + ":00.000Z";
    }
}
