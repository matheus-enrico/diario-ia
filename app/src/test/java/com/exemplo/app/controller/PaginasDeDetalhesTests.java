package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** O que não cabe no resumo ou numa página só: "E mais", o que ficou fora da contagem, as páginas e o comando longo. */
class PaginasDeDetalhesTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";

    private final List<String> linhas = new ArrayList<>();

    @Test
    void comMaisDeCincoLinhasAsQueSobramSeJuntamNaQuinta() throws Exception {
        acao("Edit", "file_path", LOJA + "/a", "certo");
        for (String comando : List.of("mvn test", "rm a", "npm install", "make")) {
            acao("Bash", "command", comando, "certo");
        }
        assertThat(bloco().frases()).containsExactly("Alterou 1 arquivo", "Rodou os testes 1 vez: passou", "Apagou 1 vez", "Instalou 1 vez",
                "Compilou 1 vez");

        acao("Bash", "command", "make", "certo");
        acao("WebFetch", "url", "https://a.io", "certo");
        assertThat(bloco().frases()).hasSize(5).endsWith("Instalou 1 vez", "E mais: compilou 2 vezes, acessou 1 site");

        acao("Bash", "command", "ls", "certo");
        PaginaLida.Bloco bloco = bloco();
        assertThat(bloco.frases()).hasSize(5).endsWith("E mais: compilou 2 vezes, acessou 1 site, rodou 1 outro comando");
        assertThat(detalhes(bloco, "compilou 2 vezes").texto()).contains("Compilou 2 vezes", "2 ações");
        assertThat(detalhes(bloco, "acessou 1 site").texto()).contains("Acessou o site a.io", "1 site");
        assertThat(detalhes(bloco, "rodou 1 outro comando").textos("detalhe")).containsExactly("ls");
    }

    @Test
    void acaoNaoExecutadaApareceForaDaContagem() throws Exception {
        acao("Bash", "command", "make a", "certo");
        acao("Bash", "command", "make b", "recusada");
        acao("Bash", "command", "rm c && mvn test", "recusada");
        acao("Read", "file_path", LOJA + "/d", "recusada");
        PaginaLida.Bloco bloco = bloco();

        assertThat(bloco.frases()).containsExactly("Compilou 1 vez");
        PaginaLida linha = detalhes(bloco, "Compilou 1 vez");
        assertThat(linha.textos("quantidade")).containsExactly("1 ação");
        assertThat(linha.textos("item", "acao")).containsExactly(List.of("10:00 compilou make a sucesso"));
        assertThat(linha.textos("grupo")).containsExactly("Não executadas");
        assertThat(linha.textos("avulso", "acao")).containsExactly(List.of("10:01 compilou make b não executada"));

        assertThat(bloco.fora()).extracting(PaginaLida.Link::texto).containsExactly("Fora da contagem");
        PaginaLida fora = PaginaLida.de(pagina(bloco.fora().getFirst().endereco()));
        assertThat(bloco.fora().getFirst().endereco()).endsWith("linha=fora");
        assertThat(fora.textos("quantidade")).isEmpty();
        assertThat(fora.textos("grupo")).containsExactly("Não executadas");
        assertThat(fora.textos("acao")).containsExactly("10:01 compilou make b não executada",
                "10:02 rodou testes, apagou rm c && mvn test não executada", "10:03 leu " + LOJA + "/d não executada");
        // Uma linha em que tudo foi recusado também abre, sem quantidade.
        PaginaLida testes = PaginaLida.de(pagina(bloco.fora().getFirst().endereco().replace("fora", "testes")));
        assertThat(testes.texto()).contains("Nada nesta linha neste dia.");
        assertThat(testes.textos("acao")).containsExactly("10:02 rodou testes rm c && mvn test não executada");
    }

    @Test
    void arquivoSemSucessoApareceForaDaContagem() throws Exception {
        acao("Edit", "file_path", LOJA + "/a", "certo");
        acao("Edit", "file_path", LOJA + "/a", "falhou");
        acao("Write", "file_path", LOJA + "/b", "nada");
        acao("Edit", "file_path", LOJA + "/c", "recusada");
        PaginaLida.Bloco bloco = bloco();

        PaginaLida arquivos = detalhes(bloco, "Alterou 1 arquivo");
        assertThat(arquivos.textos("quantidade")).containsExactly("1 arquivo");
        assertThat(arquivos.textos("item", "acao")).containsExactly(List.of("10:00 alterou sucesso"));
        assertThat(arquivos.textos("grupo")).containsExactly("Não executadas", "Sem sucesso");
        List<String> semContar = List.of("10:03 alterou " + LOJA + "/c não executada", "10:01 alterou " + LOJA + "/a falha",
                "10:02 alterou " + LOJA + "/b desconhecido");
        assertThat(arquivos.textos("avulso", "acao")).isEqualTo(semContar.stream().map(List::of).toList());
        assertThat(PaginaLida.de(pagina(bloco.fora().getFirst().endereco())).textos("acao")).isEqualTo(semContar);
    }

    @Test
    void projetoQueSoTemAcoesDeForaTambemGanhaBloco() throws Exception {
        acao("Read", "file_path", LOJA + "/d", "recusada");
        PaginaLida.Bloco bloco = bloco();

        assertThat(bloco.projeto()).isEqualTo("loja-api");
        assertThat(bloco.frases()).isEmpty();
        assertThat(PaginaLida.de(pagina(bloco.fora().getFirst().endereco())).textos("acao"))
                .containsExactly("10:00 leu " + LOJA + "/d não executada");

        comecaVazio();
        linhas.clear();
        acao("Bash", "command", "ls", "falhou");
        assertThat(bloco().fora()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"100, 1, 100", "101, 2, 1", "250, 3, 50"})
    void cadaPaginaTemCemAcoes(int quantas, int paginas, int naUltima) throws Exception {
        for (int i = 0; i < quantas; i++) {
            acao("Bash", "command", "ls " + i, "certo");
        }
        String endereco = bloco().linhas().getFirst().endereco();
        List<String> todas = new ArrayList<>();
        for (int numero = 1; numero <= paginas; numero++) {
            PaginaLida pagina = PaginaLida.de(pagina(numero == 1 ? endereco : endereco + "&pagina=" + numero));
            assertThat(pagina.textos("quantidade")).containsExactly(quantas + " ações");
            assertThat(pagina.textos("acao")).hasSize(numero == paginas ? naUltima : 100);
            assertThat(pagina.textos("pagina")).isEqualTo(paginas == 1 ? List.of() : List.of("Página " + numero + " de " + paginas));
            assertThat(pagina.links().stream().map(PaginaLida.Link::texto).filter(texto -> texto.startsWith("Página"))).isEqualTo(
                    Stream.of(numero > 1 ? "Página anterior" : "", numero < paginas ? "Página seguinte" : "")
                            .filter(texto -> !texto.isEmpty()).toList());
            todas.addAll(pagina.textos("detalhe"));
        }
        assertThat(todas).isEqualTo(IntStream.range(0, quantas).mapToObj(i -> "ls " + i).toList());
        for (String fora : List.of(paginas + 1 + "", "0", "-1", "x", "", "99999999999", "1.0")) {
            assertThat(pede("GET", endereco + "&pagina=" + fora, "Host: localhost").codigo()).as(fora).isEqualTo(404);
        }
    }

    @Test
    void oItemQueAtravessaAPaginaRepeteOTitulo() throws Exception {
        for (int i = 0; i < 101; i++) {
            acao("Edit", "file_path", LOJA + (i == 0 ? "/a" : "/b"), "certo");
        }
        acao("Edit", "file_path", LOJA + "/c", "falhou");
        String endereco = bloco().linhas().getFirst().endereco();

        PaginaLida primeira = PaginaLida.de(pagina(endereco));
        PaginaLida segunda = PaginaLida.de(pagina(endereco + "&pagina=2"));

        assertThat(primeira.textos("alvo")).containsExactly(LOJA + "/a", LOJA + "/b");
        assertThat(segunda.textos("alvo")).containsExactly(LOJA + "/b");
        assertThat(primeira.textos("quantidade")).isEqualTo(segunda.textos("quantidade")).containsExactly("2 arquivos");
        assertThat(primeira.textos("grupo")).isEmpty();
        assertThat(segunda.textos("grupo")).containsExactly("Sem sucesso");
        assertThat(segunda.textos("acao")).hasSize(2);
    }

    @Test
    void comandoLongoApareceCortadoEAbreInteiroSemPartirEmoji() throws Exception {
        String justo = "x".repeat(300);
        String longo = "y".repeat(301);
        String simples = "z".repeat(299) + "😀 fim";
        String composto = "w".repeat(297) + "👩‍👩‍👧 fim";
        String acentos = "e" + "\u0301".repeat(700);
        for (String comando : List.of(justo, longo, simples, composto, acentos)) {
            acao("Bash", "command", comando, "certo");
        }
        String endereco = bloco().linhas().getFirst().endereco();
        PaginaLida pagina = PaginaLida.de(pagina(endereco));

        assertThat(pagina.textos("detalhe")).containsExactly(justo, longo, simples, composto, acentos);
        assertThat(pagina.textos("comeco")).containsExactly("y".repeat(300) + "…", "z".repeat(299) + "…", "w".repeat(297) + "…",
                acentos.substring(0, 300) + "…");
        assertThat(pagina(endereco)).contains("<details>", "<summary>").doesNotContain("<script", "onclick", "�");
    }

    private PaginaLida.Bloco bloco() throws Exception {
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
        return dia(DIA).blocos().getFirst();
    }

    private PaginaLida detalhes(PaginaLida.Bloco bloco, String link) throws Exception {
        return PaginaLida.de(pagina(bloco.linhas().stream().filter(linha -> linha.texto().equals(link)).findFirst().orElseThrow().endereco()));
    }

    /** Uma ação por minuto, a partir das 10:00. */
    private void acao(String ferramenta, String campo, String valor, String resultado) {
        int numero = (int) linhas.stream().filter(linha -> linha.contains("tool_use\"")).count();
        String hora = DIA + "T%02d:%02d:00.000Z".formatted(10 + numero / 60, numero % 60);
        String codigo = "toolu_" + numero;
        linhas.add(uso("s1", LOJA, hora, codigo, ferramenta, campo, valor));
        switch (resultado) {
            case "certo" -> linhas.add(deuCerto("s1", hora, codigo));
            case "falhou" -> linhas.add(falhou("s1", hora, codigo));
            case "recusada" -> linhas.add(recusada("s1", hora, codigo));
            default -> { }
        }
    }
}
