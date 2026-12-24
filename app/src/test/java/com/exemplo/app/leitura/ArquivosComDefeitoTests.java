package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.exemplo.app.TesteDoDiario;
import com.exemplo.app.client.claudecode.PastaDeRegistros;
import com.exemplo.app.client.claudecode.Registro;
import com.exemplo.app.model.PosicaoLida;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ArquivosComDefeitoTests extends TesteDoDiario {

    private static final Duration SEM_TRAVAR = Duration.ofSeconds(20);

    @TempDir
    Path fora;

    @Test
    void atalhoParaForaNaoESeguido() throws Exception {
        escreve("dentro/s1.jsonl", acao("s1", "loja-api"));
        Path arquivoDeFora = Files.writeString(fora.resolve("fora.jsonl"), acao("s2", "fora") + "\n");
        Files.createSymbolicLink(ENTRADA.resolve("atalho.jsonl"), arquivoDeFora);
        Files.createSymbolicLink(ENTRADA.resolve("atalho-de-pasta"), fora);
        Files.createSymbolicLink(ENTRADA.resolve("quebrado.jsonl"), fora.resolve("nao-existe"));
        fila(ENTRADA.resolve("fila.jsonl"));

        assertTimeoutPreemptively(SEM_TRAVAR, rodada::executa);

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    @Test
    void atalhoParaDentroDaPropriaPastaTambemNaoESeguido() throws Exception {
        Path dentro = escreve("dentro/s1.jsonl", acao("s1", "loja-api"));
        Files.createSymbolicLink(ENTRADA.resolve("atalho-interno.jsonl"), dentro);
        Files.createSymbolicLink(ENTRADA.resolve("pasta-interna"), dentro.getParent());

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
        assertThat(banco.sql("SELECT count(*) FROM arquivo_lido").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void arquivoQueSomeDepoisDeAchadoNaoImpedeOsOutros(CapturedOutput saida) throws Exception {
        Path some = escreve("a.jsonl", acao("s1", "sumiu"));
        escreve("b.jsonl", acao("s2", "loja-api"));
        PastaDeRegistros registros = new PastaDeRegistros(ENTRADA);
        List<Registro> achados = registros.registros().registros();
        Files.delete(some);

        assertThatThrownBy(() -> registros.le(achados.getFirst(), PosicaoLida.inicio(achados.getFirst().chave())))
                .isInstanceOf(IOException.class);
        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
    }

    /** Entre achar os arquivos e abrir cada um passa tempo: alguém pode trocar o que já foi conferido. */
    @Test
    void oQueFoiTrocadoDepoisDeAchadoTambemNaoELido() throws Exception {
        Path pasta = escreve("a/s1.jsonl", acao("s1", "loja-api")).getParent();
        Path arquivo = escreve("b/s2.jsonl", acao("s2", "loja-api"));
        Path virouFila = escreve("c/s3.jsonl", acao("s3", "loja-api"));
        for (String nome : List.of("s1.jsonl", "s2.jsonl")) {
            Files.writeString(fora.resolve(nome), acao("s9", "fora") + "\n");
        }
        PastaDeRegistros registros = new PastaDeRegistros(ENTRADA);
        List<Registro> achados = registros.registros().registros();
        assertThat(achados).hasSize(3);

        Files.move(pasta, ENTRADA.resolve("antiga"));
        Files.createSymbolicLink(pasta, fora);
        Files.delete(arquivo);
        Files.createSymbolicLink(arquivo, fora.resolve("s2.jsonl"));
        Files.delete(virouFila);
        fila(virouFila);

        for (Registro achado : achados) {
            assertTimeoutPreemptively(SEM_TRAVAR, () -> assertThatThrownBy(
                    () -> registros.le(achado, PosicaoLida.inicio(achado.chave()))).isInstanceOf(IOException.class));
        }
    }

    @Test
    void arquivoEPastaSemPermissaoNaoImpedemOsOutros(CapturedOutput saida) throws Exception {
        Path fechado = escreve("a.jsonl", acao("s1", "fechado"));
        Path pastaFechada = escreve("b/s2.jsonl", acao("s2", "fechado")).getParent();
        escreve("c.jsonl", acao("s3", "loja-api"));
        permite(fechado, "---------");
        permite(pastaFechada, "---------");
        try {
            assumeFalse(Files.isReadable(fechado), "o root abre tudo");
            rodada.executa();

            assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
            assertThat(saida).containsPattern("a\\.jsonl.*AccessDeniedException");
        } finally {
            permite(fechado, "rw-------");
            permite(pastaFechada, "rwx------");
        }

        rodada.executa();
        assertThat(projetosNaPagina()).containsExactlyInAnyOrder("loja-api 1 ação", "fechado 2 ações");
    }

    private static String acao(String sessao, String projeto) {
        return acoes(sessao, "/home/ana/" + projeto, "2026-12-23T14:30:00.000Z", "toolu_" + sessao);
    }

    private static void fila(Path caminho) throws IOException, InterruptedException {
        assertThat(new ProcessBuilder("mkfifo", caminho.toString()).inheritIO().start().waitFor()).isZero();
    }

    private static void permite(Path caminho, String permissao) throws IOException {
        Files.setPosixFilePermissions(caminho, PosixFilePermissions.fromString(permissao));
    }
}
