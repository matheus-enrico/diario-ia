package com.exemplo.app.controller.mcp;

import static com.exemplo.app.Linhas.bloco;
import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.RespostaDoMcp;
import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O resumo do dia, chamado pela rede e comparado com a página. */
class ResumoNoMcpTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";

    @Test
    void asFrasesSaoAsMesmasDaPagina() throws Exception {
        escreve("s1.jsonl", comBlocos("s1", LOJA, HORA, false, List.of(bloco("t1", "Bash", "command", "mvn test"),
                bloco("t2", "Bash", "command", "rm -rf /tmp/x"), bloco("t3", "Bash", "command", "npm install zod"),
                bloco("t4", "Bash", "command", "make"), bloco("t5", "WebFetch", "url", "https://spring.io"),
                bloco("t6", "Bash", "command", "ls"), bloco("t7", "Edit", "file_path", LOJA + "/a.txt"),
                bloco("t8", "Bash", "command", "touch y"))),
                falhou("s1", HORA, "t1"), deuCerto("s1", HORA, "t2"), deuCerto("s1", HORA, "t7"), recusada("s1", HORA, "t8"));
        escreve("s2.jsonl", uso("s2", "/home/bruno/loja-api", HORA, "t9", "Read", "file_path", "/home/bruno/loja-api/.env"));
        escreve("s3.jsonl", uso("s3", "/home/bruno/blog", "2026-12-20T10:00:00.000Z", "t10", "Bash", "command", "ls"));
        escreve("s4.jsonl", uso("s4", "/home/bruno/blog", "2026-12-19T10:00:00.000Z", "t11", "Read", "file_path", "/x"));
        rodada.executa();

        assertThat(dia("2026-12-23").avisos()).hasSizeGreaterThan(3);
        for (String data : List.of("2026-12-23", "2026-12-20", "2026-12-19")) {
            PaginaLida pagina = dia(data);
            List<String> esperadas = new ArrayList<>();
            pagina.avisos().forEach(aviso -> esperadas.add(aviso.texto()));
            pagina.blocos().forEach(bloco -> esperadas.addAll(bloco.frases()));

            RespostaDoMcp resumo = mcp("resumo_do_dia", "data", data);

            assertThat(resumo.erro()).isFalse();
            assertThat(resumo.texto().lines().filter(linha -> linha.startsWith("- ") && !linha.contains("fora da contagem"))
                    .map(linha -> linha.substring(2))).as(data).containsExactlyElementsOf(esperadas);
            assertThat(resumo.texto().lines().filter(linha -> linha.contains("fora da contagem"))).as(data)
                    .hasSize((int) pagina.blocos().stream().filter(bloco -> !bloco.fora().isEmpty()).count());
        }
        assertThat(mcp("resumo_do_dia", "data", "2026-12-23").texto()).contains("Resumo de quarta-feira, 23 de dezembro de 2026\n"
                + "Merece atenção:\n- loja-api (/home/ana/loja-api): ", "\nProjeto loja-api (/home/ana/loja-api):\n- ");
        assertThat(mcp("resumo_do_dia", "data", "2026-12-19").texto()).contains("Neste dia, a IA só leu arquivos.");
    }

    @Test
    void diaSemAcoesDizIssoEQualOUltimoQueTem() throws Exception {
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "t1", "Bash", "command", "ls"));
        rodada.executa();

        RespostaDoMcp resumo = mcp("resumo_do_dia", "data", "2026-12-25");

        assertThat(resumo.erro()).isFalse();
        assertThat(resumo.texto()).endsWith("Nenhuma ação neste dia.\nO último dia com ações é 2026-12-23, quarta-feira, 23 de "
                + "dezembro de 2026.");
    }

    @Test
    void diarioVazioDizOMotivoQueAPaginaDiz() throws Exception {
        rodada.executa();

        assertThat(mcp("resumo_do_dia", "data", "2026-12-23").texto()).contains("A pasta de registros está vazia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"data\":\"ontem\"}", "{\"data\":\"2026-02-30\"}", "{\"data\":\"23/12/2026\"}", "{\"data\":\"\"}", "{}",
            "{\"data\":\"+12026-01-01\"}"})
    void dataMalEscritaDizComoEscrever(String argumentos) throws Exception {
        RespostaDoMcp resposta = RespostaDoMcp.de(porta, "resumo_do_dia", argumentos);

        assertThat(resposta.erro()).isTrue();
        assertThat(resposta.texto()).isEqualTo("A data não foi entendida. Escreva uma data que exista, com ano, mês e dia, assim: "
                + "2026-12-23.");
    }
}
