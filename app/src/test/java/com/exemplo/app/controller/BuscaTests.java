package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.mensagem;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BuscaTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final String LOJA = "/home/ana/loja-api";
    private static final String BLOG = "/home/bruno/blog";
    private static final String HORA = "2026-12-23T14:30:00.000Z";
    private static final String RESULTADO = "resultado-da-busca";

    @Test
    void ignoraAcentosEMaiusculas() throws Exception {
        guarda("A Autenticação quebrou", "nada a ver", "AUTENTICAC\u0327A\u0303O decomposta");

        for (String texto : List.of("autenticacao", "Autenticação", "AUTENTICAÇÃO", "autenticac\u0327a\u0303o")) {
            assertThat(busca("texto", texto).textos(RESULTADO, "destaque")).as(texto)
                    .containsExactlyInAnyOrder(List.of("Autenticação"), List.of("AUTENTICAC\u0327A\u0303O"));
        }
    }

    @Test
    void oComecoDeUmaPalavraTambemAcha() throws Exception {
        guarda("A autenticação quebrou", "autenticar de novo", "o token de acesso", "um tokenizador", "erro 401", "linha 4012 do v2", "v21");

        assertThat(busca("texto", "autentica").textos(RESULTADO, "destaque")).containsExactlyInAnyOrder(List.of("autenticação"), List.of("autenticar"));
        assertThat(busca("texto", "AUTÊNTICA queb").textos("trecho")).containsExactly("A autenticação quebrou");
        assertThat(busca("texto", "token").textos("trecho")).containsExactlyInAnyOrder("o token de acesso", "um tokenizador");
        assertThat(busca("texto", "tok").textos(RESULTADO)).hasSize(2);
        // O meio não conta, e com uma ou duas letras só vale a palavra inteira.
        assertThat(busca("texto", "enticar").textos(RESULTADO)).isEmpty();
        assertThat(busca("texto", "to").textos(RESULTADO)).isEmpty();
        assertThat(busca("texto", "de").textos(RESULTADO)).hasSize(2);
        // Um número vale inteiro.
        assertThat(busca("texto", "401").textos("trecho")).containsExactly("erro 401");
        assertThat(busca("texto", "v2").textos("trecho")).containsExactly("linha 4012 do v2");
    }

    @Test
    void variasPalavrasAchamMensagensQueTemTodasEmQualquerOrdem() throws Exception {
        guarda("o token expirou no login", "login sem a outra", "token sem a outra", "login: renove o token");

        for (String texto : List.of("login token", "token login", "token, login!", "login token login")) {
            assertThat(busca("texto", texto).textos("trecho")).as(texto)
                    .containsExactlyInAnyOrder("o token expirou no login", "login: renove o token");
        }
        assertThat(busca("texto", "login token outra").textos(RESULTADO)).isEmpty();
    }

    @Test
    void osMaisParecidosPrimeiroENoEmpateOsMaisNovos() throws Exception {
        escreve("s1.jsonl",
                mensagem("user", "s1", LOJA, "2026-12-21T10:00:00.000Z", "u1", "cache velho"),
                mensagem("user", "s1", LOJA, "2026-12-23T10:00:00.000Z", "u2",
                        "uma conversa bem comprida que fala de muitas coisas e só no fim cita o cache uma vez"),
                mensagem("assistant", "s1", LOJA, "2026-12-22T10:00:00.000Z", "u3", "cache novo"),
                mensagem("assistant", "s1", LOJA, "2026-12-20T10:00:00.000Z", "u4", "outra coisa"));
        rodada.executa();

        List<String> trechos = busca("texto", "cache").textos("trecho");

        assertThat(trechos).hasSize(3).startsWith("cache novo", "cache velho");
    }

    @Test
    void cadaResultadoTrazTrechoProjetoAutorDataEHora() throws Exception {
        relogio.marca(Instant.parse("2026-12-23T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        String enchimento = "palavra ".repeat(100);
        escreve("s1.jsonl", mensagem("assistant", "s1", LOJA, "2026-12-23T02:05:00.000Z", "a1",
                enchimento + "renove o token agora " + enchimento));
        escreve("s2.jsonl", mensagem("user", "s2", "/home/bruno/loja-api", "2026-12-22T12:00:00.000Z", "u1", "token"));
        rodada.executa();

        PaginaLida pagina = busca("texto", "token renove");

        assertThat(pagina.textos("quantidade")).containsExactly("1 mensagem encontrada");
        assertThat(pagina.textos("projeto-do-resultado")).containsExactly("loja-api");
        assertThat(pagina.textos(RESULTADO, "caminho")).containsExactly(List.of(LOJA));
        assertThat(pagina.textos("autor")).containsExactly("IA");
        assertThat(pagina.textos("quando")).containsExactly("22 de dezembro de 2026, 23:05");
        assertThat(pagina.textos("destaque")).containsExactly("renove", "token");
        assertThat(pagina.textos("trecho").getFirst()).startsWith("…").endsWith("…").contains("renove o token agora")
                .hasSizeLessThan(400);
        assertThat(busca("texto", "token").textos("autor")).containsExactlyInAnyOrder("IA", "Pessoa");
    }

    @Test
    void palavraComMilharesDeLetrasNaoEncheAPagina() throws Exception {
        String longa = "😀x".repeat(20) + "y".repeat(50_000) + " ";
        guarda(longa + "token " + longa + "token " + longa);

        String trecho = busca("texto", "token").textos("trecho").getFirst();

        assertThat(trecho).contains("token").hasSizeLessThan(1000);
        assertThat(busca("texto", "y".repeat(200)).textos(RESULTADO)).isEmpty();
    }

    @Test
    void vintePorPaginaComOTotal() throws Exception {
        guarda(IntStream.rangeClosed(1, 21).mapToObj(i -> "pedido & número " + i).toArray(String[]::new));

        PaginaLida primeira = busca("texto", "pedido & +número");
        PaginaLida segunda = PaginaLida.de(pagina(link(primeira, "Página seguinte")));

        assertThat(primeira.textos("quantidade")).containsExactly("21 mensagens encontradas");
        assertThat(primeira.textos(RESULTADO)).hasSize(20);
        assertThat(primeira.textos("pagina")).containsExactly("Página 1 de 2");
        assertThat(segunda.textos("quantidade")).containsExactly("21 mensagens encontradas");
        assertThat(segunda.textos(RESULTADO)).hasSize(1);
        List<String> todas = new ArrayList<>(primeira.textos("trecho"));
        todas.addAll(segunda.textos("trecho"));
        assertThat(todas).doesNotHaveDuplicates().hasSize(21);
        assertThat(link(segunda, "Página anterior")).isEqualTo("/busca?texto=pedido%20%26%20%2Bn%C3%BAmero");
        assertThat(segunda.links()).noneMatch(link -> link.texto().equals("Página seguinte"));
        for (String pagina : List.of("3", "999999999", "0", "-1", "x", "")) {
            assertThat(pede("GET", enderecoDaBusca("texto", "pedido", "pagina", pagina), DAQUI).codigo()).as(pagina)
                    .isEqualTo(404);
        }
        assertThat(pede("GET", enderecoDaBusca("texto", "inexistente", "pagina", "2"), DAQUI).codigo()).isEqualTo(404);
    }

    @Test
    void filtraPorProjeto() throws Exception {
        escreve("s1.jsonl", mensagem("user", "s1", LOJA, HORA, "u1", "deploy da loja"));
        escreve("s2.jsonl", mensagem("user", "s2", BLOG, HORA, "u2", "deploy do blog"));
        rodada.executa();
        String blog = banco.sql("SELECT id FROM projeto WHERE pasta = ?").param(BLOG).query(String.class).single();

        String html = pagina(enderecoDaBusca("texto", "deploy", "projeto", blog));

        assertThat(PaginaLida.de(html).textos("trecho")).containsExactly("deploy do blog");
        assertThat(html).contains("<option value=\"" + blog + "\" selected=\"selected\">blog</option>", ">loja-api</option>");
        assertThat(busca("texto", "deploy", "projeto", "").textos(RESULTADO)).hasSize(2);
        for (String projeto : List.of("999999", "x", "1 OR 1=1")) {
            Resposta resposta = pede("GET", enderecoDaBusca("texto", "deploy", "projeto", projeto), DAQUI);
            assertThat(resposta.codigo()).as(projeto).isEqualTo(404);
            assertThat(resposta.corpo()).contains("Projeto não encontrado");
        }
    }

    @Test
    void periodoIncluiOsDoisDiasDasPontasNoFusoDoComputador() throws Exception {
        relogio.marca(Instant.parse("2026-12-23T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        escreve("s1.jsonl",
                mensagem("user", "s1", LOJA, "2026-12-21T02:59:59.999Z", "u1", "deploy a"),
                mensagem("user", "s1", LOJA, "2026-12-21T03:00:00.000Z", "u2", "deploy b"),
                mensagem("user", "s1", LOJA, "2026-12-23T02:59:59.999Z", "u3", "deploy c"),
                mensagem("user", "s1", LOJA, "2026-12-23T03:00:00.000Z", "u4", "deploy d"));
        rodada.executa();

        assertThat(trechos("2026-12-21", "2026-12-22")).containsExactlyInAnyOrder("deploy b", "deploy c");
        assertThat(trechos("2026-12-22", "2026-12-22")).containsExactly("deploy c");
        assertThat(trechos("2026-12-22", "")).containsExactlyInAnyOrder("deploy c", "deploy d");
        assertThat(trechos("", "2026-12-20")).containsExactly("deploy a");
        assertThat(trechos("0000-01-01", "9999-12-31")).hasSize(4);
    }

    @Test
    void dataComProblemaExplicaEMantemOQueFoiDigitado() throws Exception {
        guarda("deploy");
        confereRecusa("vem antes da inicial", "2026-12-23", "2026-12-22");
        confereRecusa("A data inicial não foi entendida", "2026-02-30", "2026-12-22");
        confereRecusa("A data inicial não foi entendida", "ontem", "hoje");
        confereRecusa("A data final não foi entendida", "2026-12-23", "23/12/2026");
    }

    private void confereRecusa(String frase, String de, String ate) throws Exception {
        Resposta resposta = pede("GET", enderecoDaBusca("texto", "o \"deploy\" & <b>", "de", de, "ate", ate), DAQUI);

        assertThat(resposta.codigo()).isEqualTo(400);
        assertThat(PaginaLida.de(resposta.corpo()).textos("erro").getFirst()).contains(frase);
        assertThat(resposta.corpo()).contains("value=\"o &quot;deploy&quot; &amp; &lt;b&gt;\"", "value=\"" + de + "\"",
                "value=\"" + ate + "\"").doesNotContain(RESULTADO);
        // Um campo de data ficaria vazio com uma data que não existe.
        assertThat(resposta.corpo().contains("type=\"date\"")).isEqualTo(frase.startsWith("vem antes"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\"*-:()'", "😀 🚀", "\u0301", "_"})
    void semPalavraPedeUma(String texto) throws Exception {
        guarda("deploy \"*-:()' 😀 🚀");

        PaginaLida pagina = busca("texto", texto, "de", "2026-12-23");

        assertThat(pagina.textos("erro")).containsExactly("Escreva pelo menos uma palavra para buscar.");
        assertThat(pagina.textos("quantidade")).isEmpty();
    }

    @Test
    void acimaDe200LetrasExplicaOLimite() throws Exception {
        guarda("ç".repeat(200));

        Resposta longa = pede("GET", enderecoDaBusca("texto", "ç".repeat(201)), DAQUI);

        assertThat(longa.codigo()).isEqualTo(400);
        assertThat(longa.corpo()).contains("200 letras", "ç".repeat(201));
        assertThat(busca("texto", " " + "ç".repeat(200) + " ").textos(RESULTADO)).hasSize(1);
        assertThat(busca("texto", "ç" + "😀".repeat(199)).textos("erro")).isEmpty();
    }

    @Test
    void semResultadoSugereMenosPalavrasOuOutroPeriodo() throws Exception {
        assertThat(busca("texto", "inexistente").textos("quantidade"))
                .containsExactly("Nenhuma mensagem encontrada. Tente menos palavras ou outro período.");
    }

    @Test
    void haUmLinkParaABuscaNaPaginaDoDiaEDeVolta() throws Exception {
        assertThat(PaginaLida.de(pagina("/?dia=2026-12-20")).links()).anyMatch(link -> link.endereco().equals("/busca"));

        PaginaLida busca = PaginaLida.de(pagina("/busca"));

        assertThat(busca.links()).anyMatch(link -> link.endereco().equals("/"));
        assertThat(busca.textos("erro")).isEmpty();
        assertThat(busca.textos("quantidade")).isEmpty();
    }

    /** Sorteia palavras e sinais. O esperado é contado em Java: a mensagem tem todas as palavras, ou não tem. */
    @Test
    void buscaTrataTudoComoTexto() throws Exception {
        List<String> palavras = List.of("and", "or", "not", "near", "texto", "drop", "table", "mensagem", "rowid", "login", "é", "5");
        List<String> sinais = List.of("\"", "*", "-", ":", "(", ")", "'", ";", "--", "/*", "^", "+", "{", "}", ",", "%", "\\", "\"\"",
                "😀", "\n", "?", "$1", ":consulta", "[", "&", "#", "=");
        Random acaso = new Random(13);
        List<List<String>> mensagens = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            mensagens.add(acaso.ints(1 + acaso.nextInt(5), 0, palavras.size()).mapToObj(palavras::get).distinct().toList());
        }
        guarda(mensagens.stream().map(mensagem -> String.join(" ", mensagem)).toArray(String[]::new));
        for (String fixa : List.of("'; DROP TABLE mensagem; --", "a*b(", "AND", "NEAR(login texto, 2)", "texto:login", "login OR",
                "-login", "\"login", "login*", "NOT", "{texto}:login", "^login", "login + texto", "login\u0000texto")) {
            assertThat(pede("GET", enderecoDaBusca("texto", fixa), DAQUI).codigo()).as(fixa).isEqualTo(200);
        }
        for (int i = 0; i < 400; i++) {
            List<String> pedidas = acaso.ints(1 + acaso.nextInt(3), 0, palavras.size()).mapToObj(palavras::get).toList();
            StringBuilder texto = new StringBuilder(sinal(acaso, sinais));
            pedidas.forEach(palavra -> texto.append(acaso.nextBoolean() ? palavra : palavra.toUpperCase(Locale.ROOT))
                    .append(' ').append(sinal(acaso, sinais)).append(acaso.nextBoolean() ? " " : ""));
            long esperadas = mensagens.stream().filter(mensagem -> mensagem.containsAll(palavrasDe(texto.toString()))).count();

            String quantidade = busca("texto", texto.toString()).textos("quantidade").getFirst();

            assertThat(quantidade).as(texto.toString()).startsWith(esperadas == 0 ? "Nenhuma" : esperadas + " mensage");
        }
        assertThat(banco.sql("SELECT count(*) FROM mensagem").query(Integer.class).single()).isEqualTo(40);
    }

    private static String sinal(Random acaso, List<String> sinais) {
        return sinais.get(acaso.nextInt(sinais.size()));
    }

    private static List<String> palavrasDe(String texto) {
        List<String> palavras = new ArrayList<>(List.of(texto.toLowerCase(Locale.ROOT).split("[^a-zé0-9]+")));
        palavras.removeIf(String::isEmpty);
        return palavras;
    }

    private List<String> trechos(String de, String ate) throws Exception {
        return busca("texto", "deploy", "de", de, "ate", ate).textos("trecho");
    }

    private static String link(PaginaLida pagina, String texto) {
        return pagina.links().stream().filter(link -> link.texto().equals(texto)).findFirst().orElseThrow().endereco();
    }

    private void guarda(String... textos) throws IOException {
        escreve("s1.jsonl", IntStream.range(0, textos.length)
                .mapToObj(i -> mensagem("user", "s1", LOJA, HORA, "u" + i, textos[i])).toArray(String[]::new));
        rodada.executa();
    }
}
