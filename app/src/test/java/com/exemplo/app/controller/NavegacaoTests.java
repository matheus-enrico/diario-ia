package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Ir de um dia a outro pela própria página, e o que ela diz quando o dia não tem o que mostrar. */
class NavegacaoTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String VAZIO = "Nenhuma ação neste dia.";
    private static final String SO_LEU = "Neste dia, a IA só leu arquivos.";

    private final List<String> linhas = new ArrayList<>();

    @Test
    void osBotoesPulamParaODiaVizinhoComAcoesESomemNasPontas() throws Exception {
        comandoEm("2026-11-30", "2026-12-10", "2026-12-23");

        assertThat(botoes("2026-11-30")).containsExactly("Dia seguinte /?dia=2026-12-10");
        assertThat(botoes("2026-12-10")).containsExactly("Dia anterior /?dia=2026-11-30", "Dia seguinte /?dia=2026-12-23");
        assertThat(botoes("2026-12-23")).containsExactly("Dia anterior /?dia=2026-12-10");
        assertThat(dia("2026-12-10").texto()).doesNotContain(VAZIO, SO_LEU, "último dia");
    }

    @Test
    void diaVazioEntreDoisLevaAosVizinhosEOfereceOUltimo() throws Exception {
        comandoEm("2026-12-01", "2026-12-10", "2026-12-20");

        assertThat(botoes("2026-12-05")).containsExactly("Dia anterior /?dia=2026-12-01", "Dia seguinte /?dia=2026-12-10");
        assertThat(dia("2026-12-05").texto()).contains(VAZIO);
        assertThat(oferecido("2026-12-05")).containsExactly("domingo, 20 de dezembro de 2026 /?dia=2026-12-20");
    }

    @Test
    void hojeSemAcoesDizIssoEOfereceOUltimoDiaQueTem() throws Exception {
        comandoEm("2026-12-01", "2026-12-10");

        PaginaLida hoje = PaginaLida.de(pagina());

        assertThat(hoje.texto()).contains("quarta-feira, 23 de dezembro de 2026", VAZIO);
        assertThat(botoes("2026-12-23")).containsExactly("Dia anterior /?dia=2026-12-10");
        assertThat(oferecido("2026-12-23")).containsExactly("quinta-feira, 10 de dezembro de 2026 /?dia=2026-12-10");
        assertThat(botoes("2020-01-01")).containsExactly("Dia seguinte /?dia=2026-12-01");
        assertThat(oferecido("2020-01-01")).containsExactly("quinta-feira, 10 de dezembro de 2026 /?dia=2026-12-10");
    }

    @Test
    void semNenhumaAcaoNoBancoDizIssoSemOferecerDia() throws Exception {
        escreve("s1.jsonl", "{\"type\":\"summary\"}");
        rodada.executa();

        PaginaLida pagina = PaginaLida.de(pagina());

        assertThat(pagina.texto()).contains("Nenhuma ação encontrada nos registros.").doesNotContain(VAZIO, "último dia");
        assertThat(pagina.links()).extracting(PaginaLida.Link::endereco).containsExactly("/busca");
    }

    @Test
    void diaSoComLeiturasDizQueAIaSoLeuArquivos() throws Exception {
        linhas.add(uso("s1", LOJA, "2026-12-10T14:00:00.000Z", "toolu_1", "Read", "file_path", LOJA + "/a.txt"));
        linhas.add(deuCerto("s1", "2026-12-10T14:00:00.000Z", "toolu_1"));
        comandoEm("2026-12-23");

        assertThat(dia("2026-12-10").texto()).contains(SO_LEU).doesNotContain(VAZIO, "último dia");
        assertThat(dia("2026-12-10").blocos()).isEmpty();
        assertThat(botoes("2026-12-23")).containsExactly("Dia anterior /?dia=2026-12-10");
    }

    @Test
    void diaEmQueNadaContouNaoEDiaVazioNemSoDeLeituras() throws Exception {
        String hora = "2026-12-10T14:00:00.000Z";
        linhas.add(uso("s1", LOJA, hora, "toolu_1", "Read", "file_path", LOJA + "/a.txt"));
        linhas.add(uso("s1", LOJA, hora, "toolu_2", "Edit", "file_path", LOJA + "/a.txt"));
        linhas.add(falhou("s1", hora, "toolu_2"));
        linhas.add(uso("s1", LOJA, "2026-12-11T14:00:00.000Z", "toolu_3", "Bash", "command", "ls"));
        linhas.add(recusada("s1", hora, "toolu_3"));
        comandoEm("2026-12-23");

        for (String data : List.of("2026-12-10", "2026-12-11")) {
            assertThat(dia(data).texto()).as(data).contains("Nada deste dia entrou no resumo").doesNotContain(VAZIO, SO_LEU);
        }
    }

    @Test
    void umCampoEscolheADataSemPrecisarDeJavaScript() throws Exception {
        comandoEm("2026-12-10");

        String pagina = pagina("/?dia=2026-12-10");

        // Um formulário comum: ao enviar, o navegador pede /?dia=<data>, a mesma rota dos botões.
        assertThat(pagina).containsPattern("<form action=\"/\" method=\"get\"")
                .containsPattern("<label for=\"dia\">[^<]+</label>")
                .containsPattern("<input type=\"date\" id=\"dia\" name=\"dia\" required=\"required\" value=\"2026-12-10\"")
                .containsPattern("<button type=\"submit\">[^<]+</button>").doesNotContainIgnoringCase("<script");
        assertThat(dia("2026-12-10").resumo()).containsExactly("loja-api: Rodou 1 outro comando");
    }

    @Test
    void asDatasDasPontasEOBissextoSaoDiasComoOsOutros() throws Exception {
        comandoEm("2026-12-10");

        assertThat(botoes("0000-01-01")).containsExactly("Dia seguinte /?dia=2026-12-10");
        assertThat(botoes("2024-02-29")).containsExactly("Dia seguinte /?dia=2026-12-10");
        assertThat(botoes("9999-12-31")).containsExactly("Dia anterior /?dia=2026-12-10");
        assertThat(dia("9999-12-31").texto()).contains(VAZIO);
    }

    @Test
    void osVizinhosSeguemOFusoDoComputador() throws Exception {
        relogio.marca(Instant.parse("2026-12-23T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        linhas.add(uso("s1", LOJA, "2026-12-10T02:59:59.999Z", "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s1", LOJA, "2026-12-10T03:00:00.000Z", "toolu_2", "Bash", "command", "ls"));
        comandoEm();

        assertThat(botoes("2026-12-09")).containsExactly("Dia seguinte /?dia=2026-12-10");
        assertThat(botoes("2026-12-10")).containsExactly("Dia anterior /?dia=2026-12-09");
    }

    private void comandoEm(String... dias) throws Exception {
        for (String data : dias) {
            linhas.add(uso("s1", LOJA, data + "T14:00:00.000Z", "toolu_" + data, "Bash", "command", "ls"));
        }
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
    }

    private List<String> botoes(String data) throws Exception {
        return links(data, "Dia ");
    }

    private List<String> oferecido(String data) throws Exception {
        return links(data, "Ver o último dia com ações: ").stream().map(link -> link.replaceFirst("^[^:]*: ", "")).toList();
    }

    private List<String> links(String data, String comeco) throws Exception {
        return dia(data).links().stream().filter(link -> link.texto().startsWith(comeco))
                .map(link -> link.texto() + " " + link.endereco()).toList();
    }
}
