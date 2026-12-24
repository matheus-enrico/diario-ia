package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.acoesDeSubagente;
import static com.exemplo.app.Linhas.fala;
import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjetoDaSessaoTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";

    @Test
    void valeAPastaDaLinhaMaisAntigaMesmoLidaDepois() throws Exception {
        escreve("a.jsonl", acoes("s1", LOJA + "/web", "2026-12-23T15:00:00.000Z", "toolu_1"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("web 1 ação");

        escreve("b.jsonl",
                acoes("s1", null, "2026-12-23T13:00:00.000Z", "toolu_2"),
                fala("s1", LOJA, "2026-12-23T14:00:00.000Z"),
                fala("s1", LOJA + "/docs", "2026-12-23T16:00:00.000Z"));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void pastaDoSubagenteSoValeEnquantoNaoHouverOutra() throws Exception {
        escreve("s1/subagents/agent-1.jsonl",
                acoesDeSubagente("s1", LOJA + "/web", "2026-12-23T14:00:00.000Z", "toolu_1"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("web 1 ação");

        escreve("s1.jsonl", acoes("s1", LOJA, "2026-12-23T18:00:00.000Z", "toolu_2"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");

        escreve("s1/subagents/agent-2.jsonl",
                acoesDeSubagente("s1", LOJA + "/docs", "2026-12-23T09:00:00.000Z", "toolu_3"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 3 ações");
    }

    @Test
    void semNenhumaPastaEPastaDesconhecidaAteAparecerUma() throws Exception {
        escreve("s1.jsonl", acoes("s1", null, "2026-12-23T14:00:00.000Z", "toolu_1"));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("pasta desconhecida 1 ação");

        acrescenta("s1.jsonl", acoes("s1", LOJA, "2026-12-23T15:00:00.000Z", "toolu_2") + "\n");
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void noEmpateDeHorarioAOrdemDeLeituraNaoMudaOProjeto() throws Exception {
        String loja = acoes("s1", LOJA, "2026-12-23T14:00:00.000Z", "toolu_1");
        String blog = acoes("s1", "/home/ana/blog", "2026-12-23T14:00:00.000Z", "toolu_2");

        escreve("s1.jsonl", loja, blog);
        rodada.executa();
        List<String> lojaPrimeiro = projetosNaPagina();
        comecaVazio();
        escreve("s1.jsonl", blog, loja);
        rodada.executa();

        assertThat(projetosNaPagina()).hasSize(1).isEqualTo(lojaPrimeiro);
    }

    @Test
    void mostraOCaminhoSoDasPastasDeMesmoNome() throws Exception {
        escreve("a.jsonl",
                acoes("s1", "/home/ana/loja/api", "2026-12-23T16:00:00.000Z", "toolu_1"),
                acoes("s2", "/home/bruno/loja/api/", "2026-12-23T15:00:00.000Z", "toolu_2", "toolu_3"),
                acoes("s3", "/home/bruno/loja/api", "2026-12-23T15:00:00.000Z", "toolu_4"),
                acoes("s4", "/home/ana/blog", "2026-12-23T14:00:00.000Z", "toolu_5"),
                acoes("s5", "/", "2026-12-23T13:00:00.000Z", "toolu_6"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly(
                "api /home/ana/loja/api 1 ação", "api /home/bruno/loja/api 3 ações", "blog 1 ação", "/ 1 ação");
    }

    @Test
    void escondeSegredoNaPastaEContinuaSeparandoOsProjetos() throws Exception {
        String valor = "inventado" + "123";
        escreve("a.jsonl",
                acoes("s1", "/home/ana/DB_PASSWORD=" + valor + "/loja", "2026-12-23T16:00:00.000Z", "toolu_1"),
                acoes("s2", "/home/ana/token=" + valor, "2026-12-23T15:00:00.000Z", "toolu_2"),
                acoes("s3", "/home/ana/token=" + valor + "4", "2026-12-23T14:00:00.000Z", "toolu_3"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja 1 ação",
                "token=[OCULTO] /home/ana/token=[OCULTO] 1 ação", "token=[OCULTO] /home/ana/token=[OCULTO] 1 ação");
        assertThat(banco.sql("SELECT pasta FROM projeto").query(String.class).list())
                .contains("/home/ana/DB_PASSWORD=[OCULTO]/loja").noneMatch(pasta -> pasta.contains(valor));
    }

    @Test
    void textoDoRegistroNuncaViraHtml() throws Exception {
        String hostil = "<script>alert(1)<b title='x'>&amp;${7*7}[[${7*7}]]";
        escreve("a.jsonl",
                acoes("s1", "/home/ana/a/" + hostil, "2026-12-23T16:00:00.000Z", "toolu_1"),
                acoes("s2", "/home/ana/b/" + hostil, "2026-12-23T15:00:00.000Z", "toolu_2"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly(
                hostil + " /home/ana/a/" + hostil + " 1 ação", hostil + " /home/ana/b/" + hostil + " 1 ação");
        assertThat(pagina()).contains("&lt;script&gt;").doesNotContain("<script", "<b ");
    }

    @Test
    void textoDoRegistroNuncaViraHtmlNaBuscaNemNaConversa() throws Exception {
        String hostil = "login <script>alert(1)</script><mark>x</mark> <b title='x'>&amp;${7*7}[[${7*7}]] </mark>login\n\n  fim";
        escreve("a.jsonl", mensagem("user", "s1", "/home/ana/<i>loja", "2026-12-23T16:00:00.000Z", "u1", hostil));
        rodada.executa();

        String html = pagina(enderecoDaBusca("texto", "login"));

        assertThat(PaginaLida.de(html).textos("trecho")).containsExactly(hostil.replaceAll("\\s+", " "));
        assertThat(PaginaLida.de(html).textos("destaque")).containsExactly("login", "login");
        assertThat(html).contains("&lt;script&gt;", "&lt;mark&gt;").doesNotContain("<script", "<b ", "<mark>", "<i>");

        String conversa = pagina(PaginaLida.de(html).links().stream().map(PaginaLida.Link::endereco)
                .filter(endereco -> endereco.startsWith("/conversa")).findFirst().orElseThrow());

        assertThat(conversa).contains("&lt;script&gt;alert(1)&lt;/script&gt;", "login\n\n  fim</p>")
                .doesNotContain("<script", "<b ", "<mark", "<i>");
        assertThat(PaginaLida.de(conversa).textos("texto")).containsExactly(hostil.replaceAll("\\s+", " "));
        assertThat(pagina("/conversa?sessao=s1&mensagem=u1&texto=%22%3E%3Cscript%3E")).doesNotContain("<script");
        assertThat(pagina(enderecoDaBusca("texto", "\"><script>x</script>"))).doesNotContain("<script");
    }

    @Test
    void cwdEmBrancoViraPastaDesconhecidaEFalaDeUsuarioVenceSubagenteMaisAntigo() throws Exception {
        escreve("a.jsonl",
                acoes("s1", "   ", "2026-12-23T14:00:00.000Z", "toolu_1"),
                acoes("s2", "/home/ana/pasta desconhecida", "2026-12-23T15:00:00.000Z", "toolu_2"),
                acoesDeSubagente("s3", LOJA + "/web", "2026-12-23T13:00:00.000Z", "toolu_3"),
                fala("s3", LOJA, "2026-12-23T18:00:00.000Z"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly(
                "pasta desconhecida /home/ana/pasta desconhecida 1 ação",
                "pasta desconhecida 1 ação",
                "loja-api 1 ação");
    }

    @Test
    void repeticaoDeNomeComProjetoSemAcoesNaoMostraCaminho() throws Exception {
        escreve("a.jsonl",
                acoes("s1", "/home/ana/loja/api", "2026-12-23T16:00:00.000Z", "toolu_1"),
                fala("s2", "/home/bruno/loja/api", "2026-12-23T15:00:00.000Z"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("api 1 ação");
    }

    @Test
    void linhaSemCampoIsSidechainContaComoPrincipalEVenceSubagente() throws Exception {
        escreve("s1/subagents/agent-1.jsonl",
                acoesDeSubagente("s1", LOJA + "/web", "2026-12-23T13:00:00.000Z", "toolu_1"));
        escreve("s1.jsonl", """
                {"type":"user","uuid":"u1","sessionId":"s1","cwd":"%s","timestamp":"2026-12-23T18:00:00.000Z",\
                "message":{"role":"user","content":"oi"}}""".formatted(LOJA));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }
}
