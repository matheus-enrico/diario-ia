package com.exemplo.app.controller.mcp;

import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.RespostaDoMcp;
import com.exemplo.app.TesteDoDiario;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.util.UriComponentsBuilder;

/** As ferramentas de busca e de conversa, chamadas pela rede. */
class ConversasNoMcpTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";

    @Test
    void cadaTrechoTrazOsDadosDeleEOsValoresFuncionamEmAbrirConversa() throws Exception {
        relogio.marca(Instant.parse("2026-12-23T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        escreve("s1.jsonl", mensagem("user", "s1", LOJA, "2026-12-23T02:05:00.000Z", "u1", "renove o token"),
                mensagem("assistant", "s1", LOJA, "2026-12-23T02:06:00.000Z", "a1", "feito"));
        rodada.executa();

        RespostaDoMcp busca = mcp("buscar_conversas", "palavras", "token");

        assertThat(busca.erro()).isFalse();
        assertThat(busca.texto()).endsWith("\n\n1 mensagem encontrada\n\nData: 22 de dezembro de 2026, 23:05\nProjeto: loja-api\n"
                + "Autor: Pessoa\nSessão: s1\nMensagem: u1\nTrecho:\nrenove o token");
        RespostaDoMcp conversa = mcp("abrir_conversa", "sessao", busca.valor("Sessão").orElseThrow(), "mensagem",
                busca.valor("Mensagem").orElseThrow());
        assertThat(conversa.erro()).isFalse();
        assertThat(conversa.texto()).endsWith("Mensagem escolhida: u1\nData: 22 de dezembro de 2026, 23:05\nAutor: Pessoa\nTexto:\n"
                + "renove o token\n\nMensagem: a1\nData: 22 de dezembro de 2026, 23:06\nAutor: IA\nTexto:\nfeito");
    }

    @Test
    void buscaDevolveAte10TrechosDeAte300LetrasEDizQueHaMais() throws Exception {
        String longa = "supercalifragilistico" + "x".repeat(400);
        escreve("s1.jsonl", IntStream.range(0, 12).mapToObj(i -> mensagem("user", "s1", LOJA, hora(i), "u" + i,
                ("token " + longa + " ").repeat(5))).toArray(String[]::new));
        rodada.executa();

        RespostaDoMcp busca = mcp("buscar_conversas", "palavras", "token");

        assertThat(busca.texto()).contains("12 mensagens encontradas. Aqui estão as 10 mais parecidas");
        assertThat(busca.partes("Data: ")).hasSize(10).allSatisfy(trecho ->
                assertThat(trecho.conteudo()).hasSizeBetween(200, 300).contains("token").endsWith("… [cortado]"));
    }

    @Test
    void conversaMostra5AntesE5DepoisEDizSeHaMais() throws Exception {
        escreve("s1.jsonl", IntStream.range(10, 30).mapToObj(i -> mensagem("user", "s1", LOJA, hora(i), "u" + i, "texto " + i))
                .toArray(String[]::new));
        rodada.executa();

        RespostaDoMcp meio = mcp("abrir_conversa", "sessao", "s1", "mensagem", "u20");
        assertThat(codigos(meio)).containsExactlyElementsOf(IntStream.rangeClosed(15, 25).mapToObj(i -> "u" + i).toList());
        assertThat(meio.valor("Mensagem escolhida")).contains("u20");
        assertThat(meio.texto()).contains("antes destas: sim", "depois destas: sim");

        RespostaDoMcp comeco = mcp("abrir_conversa", "sessao", "s1", "mensagem", "u10");
        assertThat(codigos(comeco)).hasSize(6).startsWith("u10");
        assertThat(comeco.texto()).contains("antes destas: não", "depois destas: sim");
    }

    private static List<String> codigos(RespostaDoMcp conversa) {
        return conversa.texto().lines().filter(linha -> linha.startsWith("Mensagem")).map(linha -> linha.split(": ")[1]).toList();
    }

    @Test
    void buscaEAMesmaDaPagina() throws Exception {
        String segredo = "Inventado" + "55abc";
        escreve("a.jsonl", mensagem("user", "s1", LOJA, "2026-12-20T10:00:00.000Z", "a1", "A Autenticação quebrou no login"),
                mensagem("assistant", "s1", LOJA, "2026-12-21T10:00:00.000Z", "a2", "login: troque a senha: " + segredo),
                mensagem("user", "s1", LOJA, "2026-12-22T10:00:00.000Z", "a3", "login ".repeat(80) + "autenticacao"));
        escreve("b.jsonl", mensagem("user", "s2", "/home/bruno/loja-api", "2026-12-22T10:00:00.000Z", "b1", "login do Bruno"));
        escreve("c.jsonl", mensagem("user", "s3", "/home/bruno/blog", "2026-12-22T10:00:00.000Z", "c1", "login do blog"));
        rodada.executa();
        String loja = codigoDoProjeto(LOJA);
        String blog = codigoDoProjeto("/home/bruno/blog");

        for (List<String> caso : List.of(List.of("AUTENTICACAO", "", "", "", ""), List.of("login", "", "", "", ""),
                List.of("login quebrou", "", "", "", ""), List.of("login", loja, LOJA, "", ""),
                List.of("login", loja, "loja-api (" + LOJA + ")", "2026-12-21", ""), List.of("login", blog, "blog", "", ""),
                List.of("login", "", "", "2026-12-21", "2026-12-21"), List.of("senha oculto", "", "", "", ""),
                List.of("login OR \"NEAR(", "", "", "", ""))) {
            PaginaLida pagina = busca("texto", caso.get(0), "projeto", caso.get(1), "de", caso.get(3), "ate", caso.get(4));
            RespostaDoMcp resposta = mcp("buscar_conversas", "palavras", caso.get(0), "projeto", caso.get(2), "inicio", caso.get(3),
                    "fim", caso.get(4));

            List<String> daPagina = new ArrayList<>();
            for (int i = 0; i < pagina.textos("trecho").size(); i++) {
                PaginaLida.Link link = pagina.links().stream().filter(outro -> outro.endereco().startsWith("/conversa")).toList().get(i);
                daPagina.add(UriComponentsBuilder.fromUriString(link.endereco()).build().getQueryParams().getFirst("mensagem") + " "
                        + pagina.textos("quando").get(i) + " " + link.texto());
            }
            assertThat(resposta.partes("Data: ").stream().map(trecho -> trecho.valor("Mensagem").orElseThrow() + " "
                    + trecho.valor("Data").orElseThrow() + " " + trecho.conteudo().strip().replaceAll("\\s+", " ")))
                    .as("%s", caso).containsExactlyElementsOf(daPagina);
            assertThat(resposta.corpo()).doesNotContain(segredo);
        }
        assertThat(mcp("buscar_conversas", "palavras", "senha").texto()).contains("[OCULTO]");
    }

    private String codigoDoProjeto(String pasta) {
        return banco.sql("SELECT id FROM projeto WHERE pasta = :pasta").param("pasta", pasta).query(String.class).single();
    }

    @Test
    void semResultadoNaoEErro() throws Exception {
        RespostaDoMcp busca = mcp("buscar_conversas", "palavras", "nada");

        assertThat(busca.erro()).isFalse();
        assertThat(busca.texto()).startsWith(RespostaMcp.AVISO).contains("Nenhuma mensagem encontrada");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            buscar_conversas | {"palavras":""}                                         | Escreva pelo menos uma palavra
            buscar_conversas | {"palavras":"*-:()"}                                    | Escreva pelo menos uma palavra
            buscar_conversas | {}                                                      | Escreva pelo menos uma palavra
            buscar_conversas | null                                                    | Escreva pelo menos uma palavra
            buscar_conversas | {"palavras":null}                                       | Escreva pelo menos uma palavra
            buscar_conversas | {"palavras":"x","inicio":"ontem"}                       | data inicial não foi entendida
            buscar_conversas | {"palavras":"x","inicio":"2026-02-30"}                  | data inicial não foi entendida
            buscar_conversas | {"palavras":"x","fim":"23/12/2026"}                     | assim: 2026-12-23
            buscar_conversas | {"palavras":"x","inicio":"2026-12-23","fim":"2026-12-22"} | data final vem antes da inicial
            buscar_conversas | {"palavras":"x","projeto":"nenhum"}                     | Não há projeto com esse nome
            buscar_conversas | {"palavras":"x","projeto":"loja-api"}                   | mais de um projeto com esse nome
            buscar_conversas | {"palavras":["x"]}                                      | Escreva como texto, entre aspas: palavras
            buscar_conversas | {"palavras":"x","de":"2026-12-23"}                      | só recebe: palavras, projeto, inicio, fim
            abrir_conversa   | {"sessao":"nenhuma","mensagem":"u1"}                    | Não achei essa mensagem nessa sessão
            abrir_conversa   | {"sessao":"s2","mensagem":"u1"}                         | Não achei essa mensagem nessa sessão
            abrir_conversa   | {"sessao":"s1"}                                         | Não achei essa mensagem nessa sessão
            """)
    void pedidoErradoDizOQueCorrigir(String ferramenta, String argumentos, String frase) throws Exception {
        escreve("s1.jsonl", mensagem("user", "s1", LOJA, hora(1), "u1", "x"));
        escreve("s2.jsonl", mensagem("user", "s2", "/home/bruno/loja-api", hora(1), "u2", "x"));
        rodada.executa();

        RespostaDoMcp resposta = RespostaDoMcp.de(porta, ferramenta, argumentos);

        assertThat(resposta.erro()).isTrue();
        assertThat(resposta.texto()).contains(frase).doesNotContain("nenhum\"", "Exception");
    }

    @Test
    void textoLongoDemaisDizOLimite() throws Exception {
        assertThat(mcp("buscar_conversas", "palavras", "x".repeat(201)).texto()).contains("limite");
    }

    private static String hora(int minuto) {
        return "2026-12-23T14:%02d:00.000Z".formatted(minuto);
    }
}
