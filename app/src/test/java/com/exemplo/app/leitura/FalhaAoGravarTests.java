package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class FalhaAoGravarTests extends TesteDoDiario {

    /** O banco fica cheio de verdade: o SQLite recebe um limite de páginas que ele já atingiu. */
    @Test
    void falhaAoGravarNaoAvancaAPosicao(CapturedOutput saida) throws Exception {
        escreve("s1.jsonl", IntStream.range(0, 1200).mapToObj(i -> acao("toolu_" + i)).toArray(String[]::new));
        banco.sql("VACUUM").update();
        int paginas = banco.sql("PRAGMA page_count").query(Integer.class).single();
        banco.sql("PRAGMA max_page_count = " + paginas).query(Integer.class).single();
        try {
            rodada.executa();
            rodada.executa();

            assertThat(posicoes()).isZero();
            assertThat(projetosNaPagina()).isEmpty();
            assertThat(saida).contains("O arquivo s1.jsonl fica para a próxima rodada").doesNotContain("pulada");
        } finally {
            banco.sql("PRAGMA max_page_count = 1000000").query(Integer.class).single();
        }

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1200 ações");
    }

    @Test
    void linhaRecusadaPeloBancoNaoParaOArquivo(CapturedOutput saida) throws Exception {
        escreve("s1.jsonl", acao("toolu_1"), acao("toolu_junto", "toolu_ruim"),
                acoes("s2", "/home/ana/so-na-ruim", "2026-12-23T14:30:00.000Z", "toolu_ruim"), acao("toolu_4"));
        banco.sql("""
                CREATE TRIGGER recusa BEFORE INSERT ON acao WHEN NEW.codigo = 'toolu_ruim'
                BEGIN SELECT RAISE(ABORT, 'conteudo do registro'); END""").update();
        try {
            rodada.executa();
        } finally {
            banco.sql("DROP TRIGGER recusa").update();
        }
        acrescenta("s1.jsonl", acao("toolu_5") + "\n");
        rodada.executa();

        // A linha é pulada inteira: nem a outra ação dela, nem a sessão que só ela citava.
        assertThat(banco.sql("SELECT codigo FROM acao ORDER BY codigo").query(String.class).list())
                .containsExactly("toolu_1", "toolu_4", "toolu_5");
        assertThat(banco.sql("SELECT codigo FROM sessao").query(String.class).list()).containsExactly("s1");
        assertThat(projetosNaPagina()).containsExactly("loja-api 3 ações");
        List<String> puladas = saida.getAll().lines().filter(linha -> linha.contains("s1.jsonl")).toList();
        assertThat(puladas).hasSize(2);
        assertThat(puladas.getFirst()).endsWith("arquivo s1.jsonl, linha 2");
        assertThat(puladas.getLast()).endsWith("arquivo s1.jsonl, linha 3");
        assertThat(saida).doesNotContain("conteudo do registro");
    }

    private int posicoes() {
        return banco.sql("SELECT count(*) FROM arquivo_lido").query(Integer.class).single();
    }

    private static String acao(String... codigos) {
        return acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", codigos);
    }
}
