package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ConversaTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";
    private static final Instant COMECO = Instant.parse(HORA);

    @Test
    void mostraDezAntesEDezDepoisComAEscolhidaEmDestaque() throws Exception {
        guarda45();

        PaginaLida pagina = PaginaLida.de(pagina(resultado("alvo20")));

        assertThat(pagina.textos("texto")).containsExactlyElementsOf(textos(10, 30));
        assertThat(pagina.textos("escolhida", "texto")).containsExactly(List.of("fala alvo20"));
        assertThat(pagina.textos("escolhida", "marca")).containsExactly(List.of("Mensagem escolhida"));
        assertThat(pagina.textos("escolhida", "autor")).containsExactly(List.of("Pessoa"));
        assertThat(pagina.textos("escolhida", "quando")).containsExactly(List.of("23 de dezembro de 2026, 14:50"));
        assertThat(pagina.textos("autor").subList(0, 3)).containsExactly("Pessoa", "IA", "Pessoa");
        assertThat(pagina.texto()).contains("Conversa em loja-api");
    }

    @Test
    void verMaisPercorreTudoSemPularNemRepetir() throws Exception {
        guarda45();
        for (int escolhida : List.of(0, 1, 9, 10, 11, 22, 34, 35, 44)) {
            int de = Math.max(0, escolhida - 10);
            int ate = Math.min(44, escolhida + 10);
            String html = pagina(resultado("alvo" + escolhida));
            assertThat(PaginaLida.de(html).textos("texto")).containsExactlyElementsOf(textos(de, ate));
            while (de > 0) {
                String endereco = link(html, "Ver mais antes").orElseThrow();
                assertThat(endereco).endsWith("#m-c" + (100 + de));
                html = pagina(endereco);
                de = Math.max(0, de - 10);
                assertThat(PaginaLida.de(html).textos("texto")).containsExactlyElementsOf(textos(de, ate));
            }
            while (ate < 44) {
                String endereco = link(html, "Ver mais depois").orElseThrow();
                assertThat(endereco).endsWith("#m-c" + (100 + ate));
                html = pagina(endereco);
                ate = Math.min(44, ate + 10);
                assertThat(PaginaLida.de(html).textos("texto")).containsExactlyElementsOf(textos(de, ate));
            }
            assertThat(link(html, "Ver mais antes")).isEmpty();
            assertThat(link(html, "Ver mais depois")).isEmpty();
            assertThat(PaginaLida.de(html).textos("escolhida", "texto")).containsExactly(List.of("fala alvo" + escolhida));
        }
    }

    @Test
    void mesmaHoraTemSempreAMesmaOrdem() throws Exception {
        List<String> linhas = new ArrayList<>(IntStream.range(100, 130)
                .mapToObj(i -> mensagem("user", "s1", LOJA, HORA, "c" + i, "fala " + i)).toList());
        List<String> esperada = IntStream.range(100, 130).mapToObj(i -> "fala " + i).toList();
        for (int semente = 0; semente < 5; semente++) {
            comecaVazio();
            Collections.shuffle(linhas, new Random(semente));
            escreve("s1.jsonl", linhas.toArray(String[]::new));
            rodada.executa();

            assertThat(PaginaLida.de(pagina("/conversa?sessao=s1&mensagem=c115&antes=15&depois=14")).textos("texto"))
                    .containsExactlyElementsOf(esperada);
            assertThat(PaginaLida.de(pagina("/conversa?sessao=s1&mensagem=c115")).textos("texto"))
                    .containsExactlyElementsOf(esperada.subList(5, 26));
        }
    }

    @Test
    void oQueNaoExisteOuEDeOutraSessaoE404ComPaginaPropria() throws Exception {
        escreve("a.jsonl", mensagem("user", "s1", LOJA, HORA, "u1", "segredo da s1"),
                mensagem("user", "s2", LOJA, HORA, "u2", "da s2"));
        rodada.executa();

        for (String endereco : List.of("/conversa", "/conversa?sessao=s1", "/conversa?mensagem=u1", "/conversa?sessao=s9&mensagem=u1",
                "/conversa?sessao=s1&mensagem=u9", "/conversa?sessao=s2&mensagem=u1", "/conversa?sessao=s1&mensagem=%27%20OR%201=1")) {
            Resposta resposta = pede("GET", endereco, DAQUI);
            assertThat(resposta.codigo()).as(endereco).isEqualTo(404);
            assertThat(resposta.corpo()).as(endereco).contains("<h1>Conversa não encontrada</h1>").doesNotContain("segredo da s1");
        }
        for (String errado : List.of("-1", "x", "", "999999999999")) {
            assertThat(pede("GET", "/conversa?sessao=s1&mensagem=u1&antes=" + errado, DAQUI).codigo()).as(errado).isEqualTo(404);
            assertThat(pede("GET", "/conversa?sessao=s1&mensagem=u1&depois=" + errado, DAQUI).codigo()).as(errado).isEqualTo(404);
        }
    }

    @Test
    void daParaVoltarABuscaComOQueFoiDigitado() throws Exception {
        guarda45();
        String projeto = banco.sql("SELECT id FROM projeto WHERE pasta = ?").param(LOJA).query(String.class).single();
        String busca = enderecoDaBusca("texto", "fala & \"+fala\" #",
                "projeto", projeto, "de", "2026-12-23", "ate", "2026-12-24", "pagina", "2");
        PaginaLida resultados = PaginaLida.de(pagina(busca));

        String conversa = pagina(resultados.links().stream().map(PaginaLida.Link::endereco).filter(endereco -> endereco.startsWith("/conversa"))
                .findFirst().orElseThrow());
        String maisUma = pagina(link(conversa, "Ver mais depois").orElseThrow());

        for (String html : List.of(conversa, maisUma)) {
            String volta = link(html, "Voltar para a busca").orElseThrow();
            PaginaLida deVolta = PaginaLida.de(pagina(volta));
            assertThat(deVolta.textos("resultado-da-busca")).isEqualTo(resultados.textos("resultado-da-busca")).hasSize(20);
            assertThat(pagina(volta)).isEqualTo(pagina(busca)).contains("value=\"fala &amp; &quot;+fala&quot; #\"");
        }
        assertThat(link(pagina("/conversa?sessao=s1&mensagem=c100"), "Voltar para a busca")).contains("/busca");
    }

    /** Uma por minuto, com a pessoa e a IA se alternando, gravadas fora de ordem. */
    private void guarda45() throws Exception {
        List<String> linhas = new ArrayList<>(IntStream.range(0, 45).mapToObj(i -> mensagem(i % 2 == 0 ? "user" : "assistant",
                "s1", LOJA, COMECO.plusSeconds(60L * i).toString(), "c" + (100 + i), "fala alvo" + i)).toList());
        Collections.shuffle(linhas, new Random(45));
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        escreve("s2.jsonl", mensagem("user", "s2", LOJA, COMECO.plusSeconds(90).toString(), "x1", "de outra conversa"));
        rodada.executa();
    }

    private static List<String> textos(int de, int ate) {
        return IntStream.rangeClosed(de, ate).mapToObj(i -> "fala alvo" + i).toList();
    }

    /** O endereço que se abre ao clicar no único resultado. */
    private String resultado(String palavra) throws Exception {
        return busca("texto", palavra).links().stream().map(PaginaLida.Link::endereco)
                .filter(endereco -> endereco.startsWith("/conversa")).findFirst().orElseThrow();
    }

    private static Optional<String> link(String html, String texto) throws Exception {
        return PaginaLida.de(html).links().stream().filter(link -> link.texto().equals(texto))
                .map(PaginaLida.Link::endereco).findFirst();
    }
}
