package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ContinuacaoTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";

    @Test
    void leSoOQueFoiAcrescentadoAPartirDaPosicaoGuardada() throws Exception {
        Path registro = escreve("s1.jsonl", acao(1), acao(2));
        rodada.executa();
        assertThat(posicaoGuardada()).isEqualTo(Files.size(registro));

        // Se o começo fosse relido, as ações 1 e 2 voltariam a existir.
        banco.sql("DELETE FROM acao").update();
        acrescenta("s1.jsonl", acao(3) + "\n");
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
        assertThat(posicaoGuardada()).isEqualTo(Files.size(registro));
        assertThat(linhasGuardadas()).isEqualTo(3);
    }

    @Test
    void ultimaLinhaSemQuebraFicaParaDepoisEApareceUmaVez() throws Exception {
        Path registro = escreve("s1.jsonl", acao(1));
        long fimDaPrimeira = Files.size(registro);
        acrescenta("s1.jsonl", acao(2));
        rodada.executa();
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
        assertThat(posicaoGuardada()).isEqualTo(fimDaPrimeira);

        acrescenta("s1.jsonl", "\n");
        rodada.executa();
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void arquivoQueEncolheuELidoDoInicioSemDuplicar() throws Exception {
        String comeco = linhaLonga(0);
        escreve("s1.jsonl", comeco, acao(1), acao(2), acao(3));
        rodada.executa();

        escreve("s1.jsonl", comeco, acao(1), acao(4));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 5 ações");
    }

    @Test
    void arquivoEsvaziadoRecomecaMesmoQueVolteMaior() throws Exception {
        String comeco = linhaLonga(0);
        escreve("s1.jsonl", comeco, acao(1));
        rodada.executa();

        Files.writeString(ENTRADA.resolve("s1.jsonl"), "");
        rodada.executa();
        escreve("s1.jsonl", comeco, acao(2), acao(3));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 4 ações");
    }

    @Test
    void arquivoComOutroComecoELidoDoInicioSemDuplicar() throws Exception {
        escreve("s1.jsonl", acao(1), acao(2));
        rodada.executa();

        escreve("s1.jsonl", acao(4), acao(2), acao(3));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 4 ações");
    }

    @Test
    void arquivoComMesmoTamanhoEOutroComecoELidoDoInicioSemDuplicar() throws Exception {
        escreve("s1.jsonl", acao(1), acao(2));
        rodada.executa();

        escreve("s1.jsonl", acao(4), acao(2));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 3 ações");
    }

    @Test
    void arquivoVazioDepoisRecebeLinhasEIgnoraOutrasExtensoes() throws Exception {
        FileTime fixa = FileTime.from(Instant.parse("2026-12-01T10:00:00Z"));
        Path vazio = Files.writeString(ENTRADA.resolve("vazio.jsonl"), "");
        Files.setLastModifiedTime(vazio, fixa);
        escreve("ignorado.json", acao(1));
        escreve("backup.jsonl.bak", acao(2));
        escreve("a/b/c/fundo.jsonl", acao(3));
        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");

        acrescenta("vazio.jsonl", acao(4) + "\n");
        Files.setLastModifiedTime(vazio, fixa);
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void arquivoApagadoNaoTiraNadaDaPagina() throws Exception {
        Path registro = escreve("s1.jsonl", acao(1));
        rodada.executa();

        Files.delete(registro);
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void leArquivoComMaisLinhasEMaisBytesDoQueCabemNumLote() throws Exception {
        escreve("s1.jsonl", IntStream.range(0, 1203).mapToObj(ContinuacaoTests::acao).toArray(String[]::new));
        String grande = acao(2000).replace("Vou fazer", "ã".repeat(2_500_000));
        escreve("s2.jsonl", acao(2001), grande, acao(2002));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1206 ações");
    }

    @Test
    void umaPastaQueSumiuNaoDerrubaARodadaSeguinte() throws Exception {
        Files.delete(ENTRADA);
        rodada.executa();

        escreve("s1.jsonl", acao(1));
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void leituraNaoMexeNosRegistros() throws Exception {
        escreve("loja/s1.jsonl", acao(1), "linha estragada", acao(2));
        acrescenta("loja/s1.jsonl", acao(3));
        escreve("loja/s1/subagents/agent-1.jsonl", acao(4));
        escreve("loja/notas.txt", "não é registro");
        Files.setLastModifiedTime(ENTRADA.resolve("loja/s1.jsonl"),
                FileTime.from(Instant.parse("2026-12-01T10:00:00Z")));
        Map<String, String> antes = retrato();

        rodada.executa();
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 3 ações");
        assertThat(retrato()).isEqualTo(antes);
    }

    private static String acao(int numero) {
        return acoes("s1", LOJA, "2026-12-23T14:30:00.000Z", "toolu_" + numero);
    }

    /** Maior que o pedaço do começo que a leitura confere: com ela na frente, a troca do resto não aparece ali. */
    private static String linhaLonga(int numero) {
        return acao(numero).replace("Vou fazer", "x".repeat(5000));
    }

    private long posicaoGuardada() {
        return banco.sql("SELECT posicao FROM arquivo_lido").query(Long.class).single();
    }

    private long linhasGuardadas() {
        return banco.sql("SELECT linhas FROM arquivo_lido").query(Long.class).single();
    }

    /** Cada arquivo e cada pasta, com data, permissões e conteúdo. */
    private static Map<String, String> retrato() throws IOException {
        Map<String, String> retrato = new TreeMap<>();
        try (Stream<Path> tudo = Files.walk(ENTRADA)) {
            for (Path item : tudo.toList()) {
                retrato.put(item.toString(), Files.getLastModifiedTime(item)
                        + PosixFilePermissions.toString(Files.getPosixFilePermissions(item))
                        + (Files.isDirectory(item) ? "" : Files.readString(item)));
            }
        }
        return retrato;
    }
}
