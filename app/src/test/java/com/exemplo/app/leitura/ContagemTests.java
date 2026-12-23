package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.acoesDeSubagente;
import static com.exemplo.app.Linhas.fala;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import org.junit.jupiter.api.Test;

class ContagemTests extends TesteDoDiario {

    @Test
    void mostraCadaProjetoComOTotalDeAcoes() throws Exception {
        escreve("loja/s1.jsonl",
                fala("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z"),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:05.000Z", "toolu_1"),
                acoes("s1", "/home/ana/loja-api", "2026-12-24T14:30:06.000Z", "toolu_2"));
        escreve("blog/s2.jsonl", acoes("s2", "/home/ana/blog", "2026-12-22T10:00:00.000Z", "toolu_3"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações", "blog 1 ação");
    }

    @Test
    void contaCadaBlocoDaMesmaLinhaEAsAcoesDoSubagente() throws Exception {
        escreve("loja/s1.jsonl", acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1", "toolu_2"));
        escreve("loja/s1/subagents/agent-1.jsonl",
                acoesDeSubagente("s1", "/home/ana/loja-api/web", "2026-12-23T14:31:00.000Z", "toolu_3", "toolu_4"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 4 ações");
    }

    @Test
    void acaoRepetidaEmOutroArquivoContaUmaVez() throws Exception {
        String repetida = acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1");
        escreve("loja/s1.jsonl", repetida);
        escreve("loja/s2.jsonl", repetida, acoes("s2", "/home/ana/loja-api", "2026-12-23T15:00:00.000Z", "toolu_2"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void ignoraOQueNaoEAcaoEPulaLinhaEstragada() throws Exception {
        escreve("loja/s1.jsonl",
                "{\"type\":\"summary\",\"summary\":\"login\"}",
                "isto não é json",
                "[]",
                "{\"type\":\"assistant\"}",
                acoes("s1", "/home/ana/loja-api", "ontem", "toolu_1"),
                acoes("s1", "/home/ana/loja-api", "+999999999-01-01T00:00:00Z", "toolu_2"),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "código com espaço"),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_3"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void semNenhumaAcaoDizIsso() throws Exception {
        escreve("s1.jsonl", fala("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z"));
        rodada.executa();

        assertThat(pagina()).contains("Nenhuma ação encontrada nos registros.");
    }

    @Test
    void umRegistroComDoisProjetosMostraOsDoisComOsTotaisCertos() throws Exception {
        escreve("sessoes.jsonl",
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:00:00.000Z", "toolu_1", "toolu_2"),
                acoes("s2", "/home/bruno/blog", "2026-12-23T15:00:00.000Z", "toolu_3"),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T13:00:00-03:00", "toolu_4"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 3 ações", "blog 1 ação");
    }

    @Test
    void ignoraToolUseDeUsuarioERespeitaLimiteDoIdentificador() throws Exception {
        String limite = "a".repeat(100);
        String acima = "b".repeat(101);
        escreve("s1.jsonl",
                """
                        {"type":"user","uuid":"u1","sessionId":"s1","cwd":"/home/ana/loja-api",\
                        "timestamp":"2026-12-23T14:00:00.000Z","isSidechain":false,\
                        "message":{"role":"user","content":[{"type":"tool_use","id":"toolu_u","name":"Bash"}]}}""",
                """
                        {"type":"assistant","uuid":"a1","sessionId":"s1","cwd":"/home/ana/loja-api",\
                        "timestamp":"2026-12-23T14:01:00.000Z","isSidechain":false,\
                        "message":{"role":"assistant","content":"só texto"}}""",
                """
                        {"type":"assistant","uuid":"a2","sessionId":"s1","cwd":"/home/ana/loja-api",\
                        "timestamp":"2026-12-23T14:02:00.000Z","isSidechain":false,\
                        "message":{"role":"assistant","content":[null,"texto",\
                        {"type":"tool_use","id":"%s","name":"Bash"},\
                        {"type":"tool_use","id":"%s","name":"Bash"}]}}""".formatted(limite, limite),
                acoes("s1", "/home/ana/loja-api", "2026-12-23T14:03:00.000Z", acima));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }
}
