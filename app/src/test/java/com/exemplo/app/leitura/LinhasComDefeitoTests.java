package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import com.exemplo.app.client.claudecode.PastaDeRegistros;
import com.exemplo.app.client.claudecode.Registro;
import com.exemplo.app.model.PosicaoLida;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class LinhasComDefeitoTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";
    private static final int MB = 1024 * 1024;

    @Test
    void linhaEstragadaNaoEscondeAsOutras(CapturedOutput saida) throws Exception {
        List<String> estragadas = List.of(
                "isto nao e json, e conteudo",
                acao("cortada").substring(0, 90),
                "",
                "[]",
                "\"conteudo\"",
                "{\"conteudo\":1}",
                "{\"type\":7}",
                acao("sem_sessao").replace("\"sessionId\":\"s1\",", ""),
                acao("sessao_torta").replace("\"s1\"", "\"s1 conteudo\""),
                acao("sem_hora").replace("\"timestamp\"", "\"outra\""),
                acao("hora_torta").replace(HORA, "conteudo"),
                acao("ano_12026").replace(HORA, "+12026-12-23T14:30:00.000Z"),
                acao("ano_antes_de_cristo").replace(HORA, "-0001-12-23T14:30:00.000Z"),
                acao("ano_absurdo").replace(HORA, "+292278994-08-17T07:12:55.807Z"),
                acao("codigo torto"),
                comContent("{\"type\":\"tool_use\",\"id\":\"toolu_objeto\"}"),
                comContent("{\"bloco\":{\"type\":\"tool_use\",\"id\":\"toolu_dentro\"}}"),
                comContent("null"),
                comContent("7"),
                acao("sem_content").replaceFirst(",\"content\":.*$", "}}"),
                acao("sem_message").replaceFirst(",\"message\":.*$", "}"),
                acao("user_content_objeto").replace("\"type\":\"assistant\"", "\"type\":\"user\"")
                        .replaceFirst("\"content\":.*$", "\"content\":{\"bloco\":1}}}"),
                acao("timestamp_objeto").replace("\"" + HORA + "\"", "{}"));
        List<String> linhas = new ArrayList<>(List.of(acao("toolu_antes")));
        linhas.addAll(estragadas);
        linhas.add(acao("toolu_depois"));
        escreve("s1.jsonl", linhas.toArray(String[]::new));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
        for (int i = 0; i < estragadas.size(); i++) {
            assertThat(linhas(saida, "arquivo s1.jsonl, linha " + (i + 2))).as(estragadas.get(i)).isEqualTo(1);
        }
        assertThat(linhas(saida, "arquivo s1.jsonl")).isEqualTo(estragadas.size());
        assertThat(saida).doesNotContain("conteudo", "toolu_", "nao e json");
    }

    @Test
    void contentEmFormaDeObjetoNaoContaAcaoENaoCriaProjeto() throws Exception {
        escreve("s1.jsonl", comContent("{\"bloco\":{\"type\":\"tool_use\",\"id\":\"toolu_1\"}}"));

        rodada.executa();

        assertThat(projetosNaPagina()).isEmpty();
        assertThat(banco.sql("SELECT count(*) FROM sessao").query(Integer.class).single()).isZero();
    }

    @Test
    void blocosEValoresInesperadosEmCamposOpcionaisNaoDerrubamALeitura() throws Exception {
        escreve("s1.jsonl",
                comContent("[{\"type\":{}},{\"type\":[]},{\"type\":7},null,7,\"texto\",[]]"),
                acao("isSidechain_lista").replace("\"isSidechain\":false", "\"isSidechain\":[]"),
                acao("isSidechain_texto").replace("\"isSidechain\":false", "\"isSidechain\":\"nao\""),
                acao("toolu_depois"));

        rodada.executa();

        assertThat(codigos()).containsExactly("isSidechain_lista", "isSidechain_texto", "toolu_depois");
    }

    @Test
    void tipoDesconhecidoEIgnoradoSemAvisoNoLog(CapturedOutput saida) throws Exception {
        escreve("s1.jsonl", "{\"type\":\"summary\",\"summary\":\"x\"}", "{\"type\":\"system\"}", acao("toolu_1"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 1 ação");
        assertThat(saida).doesNotContain("s1.jsonl");
    }

    @Test
    void linhaEnormeNaoEntraNaMemoria(CapturedOutput saida) throws Exception {
        Path registro = escreve("s1.jsonl", acao("toolu_antes"));
        // Um buraco de 300 MB no arquivo: para quem lê, são 300 MB de bytes sem quebra de linha.
        try (FileChannel canal = FileChannel.open(registro, StandardOpenOption.WRITE)) {
            canal.write(ByteBuffer.wrap(("\n" + acao("toolu_depois") + "\n").getBytes(StandardCharsets.UTF_8)),
                    canal.size() + 300L * MB);
        }

        ThreadMXBean memoria = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long antes = memoria.getCurrentThreadAllocatedBytes();
        rodada.executa();
        long usados = memoria.getCurrentThreadAllocatedBytes() - antes;

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
        assertThat(usados).isLessThan(100L * MB);
        assertThat(saida).containsPattern("20 MB.*arquivo s1\\.jsonl, linha 2\n");
    }

    @Test
    void linhaDe20MbELidaEComUmByteAMaisEPulada(CapturedOutput saida) throws Exception {
        escreve("s1.jsonl", comTamanho("toolu_no_limite", 20 * MB), comTamanho("toolu_passou", 20 * MB + 1),
                acao("toolu_depois"));

        rodada.executa();

        assertThat(codigos()).containsExactly("toolu_depois", "toolu_no_limite");
        assertThat(linhas(saida, "arquivo s1.jsonl, linha 2")).isEqualTo(1);
        assertThat(linhas(saida, "arquivo s1.jsonl")).isEqualTo(1);
    }

    @Test
    void linhaDe4MbELida() throws Exception {
        escreve("s1.jsonl", comTamanho("toolu_grande", 4 * MB), acao("toolu_depois"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void linhaEnormeAindaSemFimEsperaENaoEscondeAsSeguintes(CapturedOutput saida) throws Exception {
        String enorme = comTamanho("toolu_enorme", 21 * MB);
        escreve("s1.jsonl", acao("toolu_antes"));
        acrescenta("s1.jsonl", enorme.substring(0, enorme.length() - 9));
        rodada.executa();
        assertThat(codigos()).containsExactly("toolu_antes");
        assertThat(saida).doesNotContain("s1.jsonl");

        acrescenta("s1.jsonl", enorme.substring(enorme.length() - 9) + "\n" + acao("toolu_depois") + "\n");
        rodada.executa();

        assertThat(codigos()).containsExactly("toolu_antes", "toolu_depois");
        assertThat(linhas(saida, "arquivo s1.jsonl, linha 2")).isEqualTo(1);
    }

    @Test
    void linhaEstragadaNoSegundoLoteMostraONumeroRealNoArquivo(CapturedOutput saida) throws Exception {
        List<String> linhas = new ArrayList<>();
        for (int i = 1; i <= 501; i++) {
            linhas.add(acao("toolu_" + i));
        }
        linhas.add("isto nao e json");
        linhas.add(acao("toolu_503"));
        escreve("s1.jsonl", linhas.toArray(String[]::new));

        rodada.executa();

        assertThat(banco.sql("SELECT count(*) FROM acao").query(Integer.class).single()).isEqualTo(502);
        assertThat(linhas(saida, "arquivo s1.jsonl, linha 502")).isEqualTo(1);
        assertThat(linhas(saida, "arquivo s1.jsonl")).isEqualTo(1);
    }

    @Test
    void linhaDe4MbComAcentosELida() throws Exception {
        String linha = acao("toolu_acentos");
        String acentos = "ã".repeat((4 * MB - linha.length()) / 2);
        escreve("s1.jsonl", linha.replace("npm start", acentos), acao("toolu_depois"));

        rodada.executa();

        assertThat(projetosNaPagina()).containsExactly("loja-api 2 ações");
    }

    @Test
    void leituraParaNoLimiteDeLinhasSemLerOQueNaoVaiUsar() throws Exception {
        List<String> linhas = new ArrayList<>();
        for (int i = 1; i <= 500; i++) {
            linhas.add(acao("toolu_" + i));
        }
        String grande = comTamanho("toolu_extra", 1024);
        for (int i = 0; i < 4500; i++) {
            linhas.add(grande.replace("toolu_extra", "toolu_extra_" + i));
        }
        escreve("s1.jsonl", linhas.toArray(String[]::new));

        PastaDeRegistros registros = new PastaDeRegistros(ENTRADA);
        Registro registro = registros.registros().registros().getFirst();
        ThreadMXBean memoria = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long antes = memoria.getCurrentThreadAllocatedBytes();
        var trecho = registros.le(registro, PosicaoLida.inicio(registro.chave()));
        long usados = memoria.getCurrentThreadAllocatedBytes() - antes;

        assertThat(trecho.linhas()).hasSize(500);
        // Com o estrago (|| em vez de &&), o laço lê os 4 MB extras inteiros antes de parar.
        assertThat(usados).isLessThan(5L * MB);
    }

    private static String acao(String codigo) {
        return acoes("s1", LOJA, HORA, codigo);
    }

    private static String comContent(String json) {
        String linha = acao("toolu_1");
        return linha.substring(0, linha.indexOf("\"content\":")) + "\"content\":" + json + "}}";
    }

    /** Uma ação cujo comando, um texto só, completa o tamanho pedido em bytes. */
    private static String comTamanho(String codigo, int bytes) {
        String linha = acao(codigo);
        return linha.replace("npm start", "x".repeat(bytes - linha.length() + "npm start".length()));
    }

    private List<String> codigos() {
        return banco.sql("SELECT codigo FROM acao ORDER BY codigo").query(String.class).list();
    }

    private static long linhas(CapturedOutput saida, String fim) {
        return saida.getAll().lines().filter(linha -> linha.endsWith(fim) || linha.contains(fim + ",")).count();
    }
}
