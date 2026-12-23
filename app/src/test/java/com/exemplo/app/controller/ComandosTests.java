package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** O que os comandos do terminal viram no resumo do dia e nos detalhes. */
class ComandosTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final String HORA = DIA + "T14:30:00.000Z";

    private final List<String> linhas = new ArrayList<>();

    @Test
    void oTesteDepoisDeMudarDePastaContaSoEmTestes() throws Exception {
        comando("cd x && mvn test", "certo");

        assertThat(resumo()).containsExactly("loja-api: Rodou os testes 1 vez: passou");
    }

    @Test
    void asLinhasSaemNaOrdemDoSpecComUmaVezEDuasVezes() throws Exception {
        comando("ls", "certo");
        comando("curl https://a.io", "certo");
        comando("make", "certo");
        comando("npm install", "certo");
        assertThat(resumo()).containsExactly("loja-api: Instalou 1 vez; Compilou 1 vez; Acessou o site a.io; Rodou 1 outro comando");

        comecaVazio();
        linhas.clear();
        comando("rm a && npm install && make", "certo");
        comando("mvn test && rm b", "certo");
        comando("mvn test", "falhou");
        comando("npm install", "falhou");
        comando("make", "nada");
        assertThat(resumo()).containsExactly(
                "loja-api: Rodou os testes 2 vezes: 1 falhou, 1 passou; Apagou 2 vezes; Instalou 2 vezes; Compilou 2 vezes");
    }

    @Test
    void cadaFraseDosTestesDizComoTerminaram() throws Exception {
        String[][] formas = {{"1 vez: passou", "certo"}, {"1 vez: falhou", "falhou"}, {"1 vez: resultado desconhecido", "nada"},
                {"2 vezes: 2 passaram", "certo", "certo"}, {"2 vezes: 1 falhou, 1 passou", "certo", "falhou"},
                {"6 vezes: 4 falharam, 2 passaram", "falhou", "certo", "falhou", "falhou", "certo", "falhou"},
                {"3 vezes: 1 falhou, 2 com resultado desconhecido", "nada", "falhou", "nada"},
                {"4 vezes: 1 falhou, 2 passaram, 1 com resultado desconhecido", "certo", "nada", "falhou", "certo"}};
        for (String[] forma : formas) {
            comecaVazio();
            linhas.clear();
            for (int i = 1; i < forma.length; i++) {
                comando("mvn test", forma[i]);
            }
            assertThat(resumo()).containsExactly("loja-api: Rodou os testes " + forma[0]);
        }
    }

    @Test
    void umComandoComVariosSitesApareceEmCadaUm() throws Exception {
        comando("curl https://A.io/x https://b.io && curl https://a.io/y", "certo");
        comando("curl http://localhost:8080", "certo");

        assertThat(resumo()).containsExactly("loja-api: Acessou 2 sites: a.io, b.io; Rodou 1 outro comando");
        PaginaLida sites = PaginaLida.de(pagina(dia(DIA).blocos().getFirst().linhas().getFirst().endereco()));
        assertThat(sites.textos("quantidade")).containsExactly("2 sites");
        assertThat(sites.textos("item", "alvo")).containsExactly(List.of("a.io"), List.of("b.io"));
        assertThat(sites.textos("acao")).hasSize(2)
                .allMatch("14:30 acessou site curl https://A.io/x https://b.io && curl https://a.io/y sucesso"::equals);
    }

    /** Sorteia comandos com um segredo que também é pedaço do caminho e do site. O esperado vem do sorteio. */
    @Test
    void valorCurtoEscondidoNaoEstragaOResto() throws Exception {
        Random acaso = new Random(3);
        List<String> formas = List.of("mysql --password %s", "DB_PASSWORD=%s npm start", "curl -u ana:%s http://localhost", "x --token=%s");
        List<String> esperados = new ArrayList<>();
        List<String> sites = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String segredo = List.of("a", "ana", "tmp", "io", "rm").get(acaso.nextInt(5));
            String site = segredo + i + "." + segredo + ".io";
            String resto = " && rm -rf /home/ana/tmp/" + segredo + " && curl https://" + site + "/" + segredo;
            String forma = formas.get(acaso.nextInt(formas.size()));
            comando(forma.formatted(segredo) + resto, "certo");
            esperados.add(forma.formatted("[OCULTO]") + resto);
            sites.add(site);
        }

        assertThat(resumo()).containsExactly("loja-api: Apagou 200 vezes; Acessou 200 sites: "
                + String.join(", ", sites.stream().limit(3).toList()) + ", ...");
        assertThat(banco.sql("SELECT detalhe FROM acao ORDER BY id").query(String.class).list()).isEqualTo(esperados);
        assertThat(banco.sql("SELECT alvo FROM efeito WHERE tipo = 'acessou_site' ORDER BY acao").query(String.class).list()).isEqualTo(sites);
    }

    @Test
    void oQueOComandoEscondeONomeDoSiteEsconde() throws Exception {
        String segredo = "inventado" + "91abc";
        comando("curl --password " + segredo + " https://" + segredo + ".a.io", "certo");
        comando("curl -d '{\"tokens\": [\"x\", \"" + segredo + "\"]}' https://" + segredo + ".b.io", "certo");
        comando("curl https://ana:" + segredo + "@c.io", "certo");

        assertThat(resumo()).containsExactly("loja-api: Acessou 3 sites: [OCULTO].a.io, [OCULTO], c.io");
        for (Path arquivo : arquivosDoBanco()) {
            assertThat(new String(Files.readAllBytes(arquivo), StandardCharsets.ISO_8859_1).contains(segredo)).isFalse();
        }
        assertThat(paginas()).noneMatch(pagina -> pagina.contains(segredo));
    }

    private List<String> resumo() throws Exception {
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
        return dia(DIA).resumo();
    }

    private void comando(String comando, String resultado) throws IOException {
        String codigo = "toolu_%04d".formatted(linhas.size());
        // Um milissegundo depois do outro, para a ordem ser a do sorteio.
        linhas.add(uso("s1", LOJA, DIA + "T14:30:00.%03dZ".formatted(linhas.size()), codigo, "Bash", "command", comando));
        switch (resultado) {
            case "certo" -> linhas.add(deuCerto("s1", HORA, codigo));
            case "falhou" -> linhas.add(falhou("s1", HORA, codigo));
            default -> { }
        }
    }
}
