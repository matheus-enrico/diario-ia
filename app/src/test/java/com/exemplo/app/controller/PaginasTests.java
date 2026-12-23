package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class PaginasTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final Pattern ENDERECO = Pattern.compile("(?:href|src|srcset|action|poster|data)\\s*=\\s*[\"']([^\"']*)");

    @Test
    void rotaQueNaoExisteMostraPaginaPropria() throws Exception {
        Resposta resposta = pede("GET", "/nao-existe", DAQUI, "Accept-Language: en-US");

        assertThat(resposta.codigo()).isEqualTo(404);
        confereErro(resposta, "Página não encontrada");
        assertThat(pede("GET", "/error", DAQUI).codigo()).isEqualTo(404);
    }

    @Test
    void metodoErradoMostraPaginaPropria() throws Exception {
        for (String metodo : List.of("POST", "PUT", "DELETE", "PATCH")) {
            Resposta resposta = pede(metodo, "/", DAQUI);

            assertThat(resposta.codigo()).as(metodo).isEqualTo(405);
            confereErro(resposta, "Pedido não aceito");
        }
    }

    @Test
    void erroInternoNaoMostraDetalheTecnico() throws Exception {
        banco.sql("ALTER TABLE acao RENAME TO acao_fora").update();
        try {
            for (String aceita : List.of("text/html", "application/json", "*/*")) {
                Resposta resposta = pede("GET", "/", DAQUI, "Accept: " + aceita);

                assertThat(resposta.codigo()).isEqualTo(500);
                confereErro(resposta, "Algo deu errado");
            }
        } finally {
            banco.sql("ALTER TABLE acao_fora RENAME TO acao").update();
        }
    }

    @Test
    void paginaQuebradaViraErro500() throws Exception {
        Resposta resposta = pede("GET", "/teste/quebrada", DAQUI);

        assertThat(resposta.codigo()).isEqualTo(500);
        confereErro(resposta, "Algo deu errado");
        assertThat(resposta.corpo()).doesNotContain("começo da página");
    }

    private static void confereErro(Resposta resposta, String titulo) {
        assertThat(resposta.corpo()).contains("<title>" + titulo + " - Diário de IA</title>",
                "<h1>" + titulo + "</h1>", "href=\"/\"", "</html>")
                .doesNotContainIgnoringCase("exception", "detalhe técnico", "sql", "com.exemplo", "org.", "tomcat",
                        "whitelabel", "acao");
        assertThat(resposta.cabecalhos().get("Content-Language")).containsExactly("pt-BR");
        assertThat(resposta.cabecalhos().get("Content-Type")).containsExactly("text/html;charset=UTF-8");
    }

    @Test
    void paginaInicialTemONomeDoDiarioEmPortuguesDoBrasil() throws Exception {
        Resposta resposta = pede("GET", "/", DAQUI, "Accept-Language: en-US");

        assertThat(resposta.corpo()).contains("<title>Diário de IA</title>", "<h1>Diário de IA</h1>");
        assertThat(resposta.cabecalhos().get("Content-Language")).containsExactly("pt-BR");
    }

    @Test
    void paginasNaoPedemNadaDeFora() throws Exception {
        escreve("s1.jsonl", acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", "toolu_1"));
        rodada.executa();

        for (Resposta pagina : List.of(pede("GET", "/", DAQUI), pede("GET", "/nao-existe", DAQUI),
                pede("POST", "/", DAQUI), pede("GET", "/teste/quebrada", DAQUI), pede("GET", "/", "Host: mau.exemplo"))) {
            assertThat(pagina.corpo()).contains("href=\"/estilo.css\"")
                    .doesNotContainIgnoringCase("<style", "<script", "style=", "javascript:", "@import")
                    .doesNotContainPattern("(?i)\\son[a-z]+\\s*=");
            List<String> enderecos = ENDERECO.matcher(pagina.corpo()).results().map(achado -> achado.group(1)).toList();
            assertThat(enderecos).isNotEmpty().allMatch(endereco -> endereco.matches("/(?!/).*"));
        }
        Resposta estilo = pede("GET", "/estilo.css", DAQUI);
        assertThat(estilo.codigo()).isEqualTo(200);
        assertThat(estilo.cabecalhos().get("Content-Type").getFirst()).startsWith("text/css");
        assertThat(estilo.corpo()).doesNotContainIgnoringCase("url(", "@import", "http");
    }
}
