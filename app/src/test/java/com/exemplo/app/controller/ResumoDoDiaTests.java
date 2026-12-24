package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.criou;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.edicao;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.retorno;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** A página de um dia: o que conta, em que linha e com que frase. */
class ResumoDoDiaTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";
    private static final String DIA = "2026-12-23";

    private final List<String> linhas = new ArrayList<>();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Write        | file_path     | /home/ana/a.txt        | loja-api: Alterou 1 arquivo",
            "Edit         | file_path     | /home/ana/a.txt        | loja-api: Alterou 1 arquivo",
            "MultiEdit    | file_path     | /home/ana/a.txt        | loja-api: Alterou 1 arquivo",
            "NotebookEdit | notebook_path | /home/ana/a.ipynb      | loja-api: Alterou 1 arquivo",
            "WebFetch     | url           | https://Spring.IO/a?b  | loja-api: Acessou o site spring.io",
            "WebFetch     | url           | http://ana:x@a.exemplo:80 | loja-api: Acessou o site a.exemplo",
            "WebFetch     | url           | sem endereço           | loja-api: Rodou 1 outro comando",
            "Edit         | outro         | x                      | loja-api: Rodou 1 outro comando",
            "Bash         | command       | rm -rf build           | loja-api: Apagou 1 vez",
            "Task         | prompt        | Ache o token           | loja-api: Rodou 1 outro comando"})
    void cadaFerramentaTemOSeuTipo(String ferramenta, String campo, String valor, String esperado) throws Exception {
        linhas.add(uso("s1", LOJA, HORA, "toolu_1", ferramenta, campo, valor));
        linhas.add(deuCerto("s1", HORA, "toolu_1"));

        assertThat(resumo()).containsExactly(esperado);
    }

    @Test
    void writeQueCriaECriouESoLerNaoEntraNoResumo() throws Exception {
        arquivo("Write", "novo.txt", "criou");
        arquivo("Edit", "velho.txt", "criou");
        arquivo("Read", "lido.txt", "certo");

        assertThat(resumo()).containsExactly("loja-api: Criou 1 arquivo e alterou 1");
    }

    @Test
    void criarEAlterarOMesmoArquivoECriouUmArquivo() throws Exception {
        arquivo("Edit", "a.txt", "certo");
        arquivo("Write", "a.txt", "criou");
        arquivo("Edit", "./a.txt", "certo");
        arquivo("Edit", "src/../a.txt", "certo");

        assertThat(resumo()).containsExactly("loja-api: Criou 1 arquivo");
    }

    @Test
    void frasesDeArquivosNoSingularENoPlural() throws Exception {
        for (int i = 0; i < 14; i++) {
            arquivo("Write", "novo" + i, "criou");
        }
        assertThat(resumo()).containsExactly("loja-api: Criou 14 arquivos");
        for (int i = 0; i < 3; i++) {
            arquivo("Edit", "velho" + i, "certo");
        }
        assertThat(resumo()).containsExactly("loja-api: Criou 14 arquivos e alterou 3");

        comecaVazio();
        linhas.clear();
        arquivo("Edit", "velho1", "certo");
        arquivo("Edit", "velho2", "certo");
        assertThat(resumo()).containsExactly("loja-api: Alterou 2 arquivos");
    }

    @Test
    void frasesDeSitesTrazemAteTresNomesNaOrdemDoAcesso() throws Exception {
        String[] frases = {"Acessou o site b.io", "Acessou 2 sites: b.io, a.io", "Acessou 3 sites: b.io, a.io, c.io",
                "Acessou 4 sites: b.io, a.io, c.io, ..."};
        String[] sites = {"b.io", "a.io", "c.io", "d.io"};
        for (int i = 0; i < sites.length; i++) {
            site("https://" + sites[i] + "/pagina", i);
            site("https://" + sites[i].toUpperCase() + "/outra", i);
            assertThat(resumo()).containsExactly("loja-api: " + frases[i]);
        }
    }

    @Test
    void asLinhasSaemNaOrdemArquivosSitesOutrosEAQueNaoTemNadaNaoAparece() throws Exception {
        linhas.add(uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s1", LOJA, HORA, "toolu_2", "Bash", "command", "ls"));
        assertThat(resumo()).containsExactly("loja-api: Rodou 2 outros comandos");

        site("https://a.io", 0);
        arquivo("Edit", "a.txt", "certo");

        assertThat(resumo())
                .containsExactly("loja-api: Alterou 1 arquivo; Acessou o site a.io; Rodou 2 outros comandos");
    }

    @Test
    void arquivoSoContaComSucessoMasSiteEComandoContamDeQualquerJeito() throws Exception {
        arquivo("Edit", "falhou.txt", "falhou");
        arquivo("Write", "sem-resultado.txt", "nada");
        linhas.add(uso("s1", LOJA, HORA, "toolu_site", "WebFetch", "url", "https://a.io"));
        linhas.add(falhou("s1", HORA, "toolu_site"));
        linhas.add(uso("s1", LOJA, HORA, "toolu_bash", "Bash", "command", "ls"));

        assertThat(resumo()).containsExactly("loja-api: Acessou o site a.io; Rodou 1 outro comando");
    }

    @Test
    void acaoNaoExecutadaNaoContaNemAvisa() throws Exception {
        arquivo("Edit", "recusado.txt", "nada");
        linhas.add(recusada("s1", HORA, "toolu_1"));
        linhas.add(uso("s1", LOJA, HORA, "toolu_b", "Bash", "command", "rm -rf /"));
        linhas.add(retorno("s1", HORA, "toolu_b", """
                "is_error":true,"content":[{"type":"text","text":"Permission to use Bash has been denied"}]""", null));
        linhas.add(uso("s1", LOJA, HORA, "toolu_c", "WebFetch", "url", "https://recusado.io"));
        linhas.add(recusada("s1", HORA, "toolu_c"));
        linhas.add(uso("s1", LOJA, HORA, "toolu_f", "Bash", "command", "cat .env && cat ~/.netrc"));
        linhas.add(recusada("s1", HORA, "toolu_f"));
        arquivo("Read", ".env", "nada");
        linhas.add(recusada("s1", HORA, "toolu_" + linhas.size()));
        linhas.add(uso("s1", LOJA, HORA, "toolu_g", "Bash", "command", "npm i zod; mvn test"));
        linhas.add(recusada("s1", HORA, "toolu_g"));
        linhas.add(comBlocos("s1", LOJA, HORA, false, List.of(edicao("toolu_h", "build.gradle", "", "implementation 'a:b:1'"))));
        linhas.add(recusada("s1", HORA, "toolu_h"));
        // O bloco existe só para levar ao que ficou de fora.
        assertThat(resumo()).containsExactly("loja-api: ");
        assertThat(dia(DIA).texto()).doesNotContain("atenção", "recusado.txt", "recusado.io", "rm -rf");

        // O texto da recusa sem is_error, ou no meio, é de uma ação que aconteceu.
        linhas.add(uso("s1", LOJA, HORA, "toolu_d", "Bash", "command", "cat a"));
        linhas.add(retorno("s1", HORA, "toolu_d", "\"content\":\"Permission denied\"", null));
        linhas.add(uso("s1", LOJA, HORA, "toolu_e", "Bash", "command", "cat b"));
        linhas.add(retorno("s1", HORA, "toolu_e", "\"is_error\":true,\"content\":\"Exit code 1: Permission denied\"", null));
        assertThat(resumo()).containsExactly("loja-api: Rodou 2 outros comandos");
    }

    @Test
    void projetosSaemDoQueTeveAcaoMaisRecenteParaOMaisAntigo() throws Exception {
        linhas.add(uso("s1", "/home/ana/antigo", "2026-12-23T10:00:00.000Z", "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s2", "/home/ana/novo", "2026-12-23T12:00:00.000Z", "toolu_2", "Bash", "command", "ls"));
        linhas.add(uso("s3", "/home/ana/meio", "2026-12-23T11:00:00.000Z", "toolu_3", "Bash", "command", "ls"));
        // A de amanhã não muda a ordem de hoje.
        linhas.add(uso("s1", "/home/ana/antigo", "2026-12-24T10:00:00.000Z", "toolu_4", "Bash", "command", "ls"));

        assertThat(resumo()).containsExactly("novo: Rodou 1 outro comando", "meio: Rodou 1 outro comando",
                "antigo: Rodou 1 outro comando");
    }

    /** A IA só tentou: quem tem a ação recusada por último não fez nada depois dos outros. */
    @Test
    void acaoRecusadaNaoMudaAOrdemDosProjetos() throws Exception {
        linhas.add(uso("s1", "/home/ana/antigo", "2026-12-23T10:00:00.000Z", "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s2", "/home/ana/novo", "2026-12-23T12:00:00.000Z", "toolu_2", "Bash", "command", "ls"));
        linhas.add(uso("s1", "/home/ana/antigo", "2026-12-23T13:00:00.000Z", "toolu_3", "Bash", "command", "ls"));
        linhas.add(recusada("s1", "2026-12-23T13:00:00.000Z", "toolu_3"));

        assertThat(resumo()).containsExactly("novo: Rodou 1 outro comando", "antigo: Rodou 1 outro comando");
    }

    @Test
    void duasCopiasDiferentesDoMesmoResultadoDaoNoMesmoEmQualquerOrdem() throws Exception {
        List<String> copias = List.of(criou("s1", HORA, "toolu_1"), deuCerto("s1", HORA, "toolu_1"),
                falhou("s1", HORA, "toolu_2"), deuCerto("s1", HORA, "toolu_2"));
        for (List<String> ordem : List.of(copias, copias.reversed())) {
            comecaVazio();
            linhas.clear();
            linhas.add(uso("s1", LOJA, HORA, "toolu_1", "Write", "file_path", LOJA + "/a.txt"));
            linhas.add(uso("s1", LOJA, HORA, "toolu_2", "Edit", "file_path", LOJA + "/b.txt"));
            linhas.addAll(ordem);

            assertThat(resumo()).containsExactly("loja-api: Criou 1 arquivo");
        }
    }

    @Test
    void semDataMostraHojeEAsAcoesNovasAparecemAoRecarregar() throws Exception {
        linhas.add(uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s1", LOJA, "2026-12-22T14:00:00.000Z", "toolu_2", "Bash", "command", "ls"));
        resumo();
        assertThat(PaginaLida.de(pagina()).resumo()).containsExactly("loja-api: Rodou 1 outro comando");
        assertThat(pagina()).contains("23 de dezembro de 2026").doesNotContainIgnoringCase("http-equiv", "refresh");

        linhas.add(uso("s1", LOJA, HORA, "toolu_3", "Bash", "command", "ls"));
        resumo();

        assertThat(PaginaLida.de(pagina()).resumo()).containsExactly("loja-api: Rodou 2 outros comandos");
    }

    @Test
    void diaSegueOFusoDoComputador() throws Exception {
        ZoneId saoPaulo = ZoneId.of("America/Sao_Paulo");
        relogio.marca(Instant.parse("2026-12-24T02:30:00Z"), saoPaulo);
        linhas.add(uso("s1", LOJA, "2026-12-24T02:59:00.000Z", "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s2", "/home/ana/blog", "2026-12-24T03:01:00.000Z", "toolu_2", "Bash", "command", "ls"));
        assertThat(resumo()).containsExactly("loja-api: Rodou 1 outro comando");
        assertThat(dia("2026-12-24").resumo()).containsExactly("blog: Rodou 1 outro comando");
        assertThat(PaginaLida.de(pagina()).resumo()).containsExactly("loja-api: Rodou 1 outro comando");

        // Fusos em que o horário de verão começa ou acaba à meia-noite, ou perto dela, ou em que um dia inteiro sumiu.
        String[][] viradas = {{"America/New_York", "2026-03-08"}, {"America/New_York", "2026-11-01"},
                {"Europe/Lisbon", "2026-03-29"}, {"Europe/Lisbon", "2026-10-25"}, {"America/Sao_Paulo", "2018-11-04"},
                {"America/Sao_Paulo", "2018-02-18"}, {"Pacific/Apia", "2011-12-31"}, {"Asia/Kathmandu", "2026-05-01"}};
        long semente = System.nanoTime();
        Random acaso = new Random(semente);
        for (String[] virada : viradas) {
            comecaVazio();
            linhas.clear();
            ZoneId fuso = ZoneId.of(virada[0]);
            relogio.marca(Instant.parse("2026-12-24T02:30:00Z"), fuso);
            LocalDate meio = LocalDate.parse(virada[1]);
            int[] porDia = new int[3];
            for (int i = 0; i < 60; i++) {
                int qual = acaso.nextInt(3);
                // As duas pontas do dia, onde o erro mora, e qualquer hora.
                int segundo = List.of(0, 60, 86_399, acaso.nextInt(86_400)).get(i % 4);
                LocalDateTime hora = meio.plusDays(qual - 1L).atStartOfDay().plusSeconds(segundo);
                if (!fuso.getRules().getValidOffsets(hora).isEmpty()) {
                    porDia[qual]++;
                    linhas.add(uso("s1", LOJA, hora.atZone(fuso).toInstant().toString(), "toolu_" + i, "Bash", "command", "ls"));
                }
            }
            le();
            for (int qual = 0; qual < 3; qual++) {
                String esperado = "loja-api: Rodou " + porDia[qual] + (porDia[qual] == 1 ? " outro comando" : " outros comandos");
                assertThat(dia(meio.plusDays(qual - 1L).toString()).resumo()).as("%s %s, semente %d", virada[0], virada[1], semente)
                        .isEqualTo(porDia[qual] == 0 ? List.of() : List.of(esperado));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-02-30", "2026-13-01", "23/12/2026", "2026-1-2", "ontem", "", "%2B2026-12-23", "2026-12-23%20",
            "2026-12-23T10:00", "-2026-12-23", "%00", "2026-12-23&dia=2026-12-22", "%3Cscript%3E"})
    void dataErradaRecebe400EExplicaComoEscrever(String data) throws Exception {
        for (String rota : List.of("/?dia=" + data, "/detalhes?projeto=1&linha=outros&dia=" + data)) {
            Resposta resposta = pede("GET", rota, DAQUI);

            assertThat(resposta.codigo()).as(rota).isEqualTo(400);
            assertThat(resposta.corpo()).contains("<h1>Data não entendida</h1>", "ano, mês e dia", "2026-12-23", "href=\"/\"")
                    .doesNotContain("ontem", "<script");
        }
    }

    @Test
    void projetosComMesmoNomeMostramOCaminhoAoLado() throws Exception {
        linhas.add(uso("s1", "/home/ana/loja", "2026-12-23T12:00:00.000Z", "toolu_1", "Bash", "command", "ls"));
        linhas.add(uso("s2", "/home/bruno/loja", "2026-12-23T11:00:00.000Z", "toolu_2", "Bash", "command", "ls"));
        linhas.add(uso("s3", "/home/ana/blog", "2026-12-23T10:00:00.000Z", "toolu_3", "Bash", "command", "ls"));
        le();

        String html = pagina("/?dia=" + DIA);

        assertThat(html).contains("/home/ana/loja", "/home/bruno/loja").doesNotContain("/home/ana/blog");
    }

    @Test
    void resultadoQueChegaDepoisOuAntesDaAcaoDaNoMesmo() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, HORA, "toolu_novo", "Write", "file_path", LOJA + "/novo.txt"),
                uso("s1", LOJA, HORA, "toolu_bash", "Bash", "command", "ls"),
                retorno("s1", HORA, "toolu_antes", "\"is_error\":false,\"content\":\"ok\"",
                        "{\"type\":\"create\",\"filePath\":\"/x\"}"));
        rodada.executa();

        assertThat(dia(DIA).resumo()).containsExactly("loja-api: Rodou 1 outro comando");
        String linkAntes = dia(DIA).blocos().getFirst().linhas().getFirst().endereco();
        assertThat(PaginaLida.de(pagina(linkAntes)).textos("acao"))
                .containsExactly("14:30 outro comando ls desconhecido");

        acrescenta("s1.jsonl", String.join("\n",
                retorno("s1", HORA, "toolu_novo", "\"is_error\":false,\"content\":\"ok\"",
                        "{\"type\":\"create\",\"filePath\":\"/x\"}"),
                retorno("s1", HORA, "toolu_bash", "\"is_error\":false,\"content\":\"ok\"", null),
                uso("s1", LOJA, HORA, "toolu_antes", "Write", "file_path", LOJA + "/antes.txt")) + "\n");
        rodada.executa();

        assertThat(dia(DIA).resumo())
                .containsExactly("loja-api: Criou 2 arquivos; Rodou 1 outro comando");
        String linkDepois = dia(DIA).blocos().getFirst().linhas().getLast().endereco();
        assertThat(PaginaLida.de(pagina(linkDepois)).textos("acao"))
                .containsExactly("14:30 outro comando ls sucesso");
    }

    @Test
    void variosResultadosNaMesmaLinhaComCreateNaoMarcamComoCriou() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, HORA, "toolu_1", "Write", "file_path", LOJA + "/a.txt"),
                uso("s1", LOJA, HORA, "toolu_2", "Bash", "command", "ls"),
                "{\"type\":\"user\",\"uuid\":\"u\",\"sessionId\":\"s1\",\"timestamp\":\"" + HORA
                        + "\",\"isSidechain\":false,\"toolUseResult\":{\"type\":\"create\"},"
                        + "\"message\":{\"role\":\"user\",\"content\":["
                        + "{\"type\":\"tool_result\",\"tool_use_id\":\"toolu_1\",\"content\":\"ok\"},"
                        + "{\"type\":\"tool_result\",\"tool_use_id\":\"toolu_2\",\"content\":\"ok\"}]}}");
        rodada.executa();

        assertThat(dia(DIA).resumo()).containsExactly("loja-api: Alterou 1 arquivo; Rodou 1 outro comando");
    }

    private List<String> resumo() throws Exception {
        le();
        return dia(DIA).resumo();
    }

    private void le() throws Exception {
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
    }

    private void site(String endereco, int minuto) {
        linhas.add(uso("s1", LOJA, "2026-12-23T14:0" + minuto + ":00.000Z", "toolu_site_" + linhas.size(), "WebFetch", "url", endereco));
    }

    private void arquivo(String ferramenta, String nome, String resultado) {
        String codigo = "toolu_" + (linhas.size() + 1);
        linhas.add(uso("s1", LOJA, HORA, codigo, ferramenta, ferramenta.startsWith("Note") ? "notebook_path" : "file_path",
                nome.startsWith(".") || nome.contains("..") ? nome : LOJA + "/" + nome));
        switch (resultado) {
            case "certo" -> linhas.add(deuCerto("s1", HORA, codigo));
            case "criou" -> linhas.add(criou("s1", HORA, codigo));
            case "falhou" -> linhas.add(falhou("s1", HORA, codigo));
            default -> { }
        }
    }
}
