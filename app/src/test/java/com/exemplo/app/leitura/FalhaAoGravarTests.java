package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.util.ArrayList;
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

    @Test
    void linhaRecusadaNoSegundoLoteMostraONumeroRealNoArquivo(CapturedOutput saida) throws Exception {
        List<String> linhas = new ArrayList<>();
        for (int i = 1; i <= 501; i++) {
            linhas.add(acao("toolu_" + i));
        }
        linhas.add(acao("toolu_ruim"));
        linhas.add(acao("toolu_503"));
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        banco.sql("""
                CREATE TRIGGER recusa BEFORE INSERT ON acao WHEN NEW.codigo = 'toolu_ruim'
                BEGIN SELECT RAISE(ABORT, 'segredo do banco'); END""").update();
        try {
            rodada.executa();
        } finally {
            banco.sql("DROP TRIGGER recusa").update();
        }

        assertThat(banco.sql("SELECT count(*) FROM acao").query(Integer.class).single()).isEqualTo(502);
        List<String> puladas = saida.getAll().lines().filter(linha -> linha.contains("s1.jsonl")).toList();
        assertThat(puladas).hasSize(1);
        assertThat(puladas.getFirst()).endsWith("arquivo s1.jsonl, linha 502");
        assertThat(saida).doesNotContain("segredo do banco");
    }

    @Test
    void falhaNoSegundoLoteMantemOPrimeiroEPosicaoDela(CapturedOutput saida) throws Exception {
        String[] primeiraParte = IntStream.range(0, 500).mapToObj(i -> acao("toolu_" + i)).toArray(String[]::new);
        escreve("s1.jsonl", primeiraParte);
        long fimDoPrimeiroLote = banco.sql("SELECT count(*) FROM acao").query(Integer.class).single();
        assertThat(fimDoPrimeiroLote).isZero();
        rodada.executa();
        assertThat(banco.sql("SELECT count(*) FROM acao").query(Integer.class).single()).isEqualTo(500);
        long posicaoDoPrimeiroLote = banco.sql("SELECT posicao FROM arquivo_lido").query(Long.class).single();

        acrescenta("s1.jsonl", String.join("\n",
                IntStream.range(500, 1200).mapToObj(i -> acao("toolu_" + i)).toList()) + "\n");
        banco.sql("VACUUM").update();
        int paginas = banco.sql("PRAGMA page_count").query(Integer.class).single();
        banco.sql("PRAGMA max_page_count = " + paginas).query(Integer.class).single();
        try {
            rodada.executa();
            assertThat(banco.sql("SELECT count(*) FROM acao").query(Integer.class).single()).isEqualTo(500);
            assertThat(banco.sql("SELECT posicao FROM arquivo_lido").query(Long.class).single())
                    .isEqualTo(posicaoDoPrimeiroLote);
        } finally {
            banco.sql("PRAGMA max_page_count = 1000000").query(Integer.class).single();
        }

        rodada.executa();
        assertThat(projetosNaPagina()).containsExactly("loja-api 1200 ações");
    }

    private int posicoes() {
        return banco.sql("SELECT count(*) FROM arquivo_lido").query(Integer.class).single();
    }

    private static String acao(String... codigos) {
        return acoes("s1", "/home/ana/loja-api", "2026-12-23T14:30:00.000Z", codigos);
    }
}
