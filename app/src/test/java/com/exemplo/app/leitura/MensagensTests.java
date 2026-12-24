package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.mensagem;
import static com.exemplo.app.Linhas.retorno;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** O que é guardado como mensagem, e o que nunca é. */
class MensagensTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";

    /** Cada linha traz a palavra "proibido", que não pode ser guardada. */
    private static Stream<Arguments> foraDaBusca() {
        return Stream.of(
                Arguments.of("isMeta", daPessoa("proibido", "\"isMeta\":true,")),
                Arguments.of("isSidechain da pessoa", daPessoa("proibido", "").replace("Sidechain\":false", "Sidechain\":true")),
                Arguments.of("isSidechain da IA", daIa("\"proibido\"").replace("Sidechain\":false", "Sidechain\":true")),
                Arguments.of("isCompactSummary", daPessoa("proibido", "\"isCompactSummary\":true,")),
                Arguments.of("origin de outro tipo", daPessoa("proibido", "\"origin\":{\"kind\":\"task-notification\"},")),
                Arguments.of("origin sem tipo", daPessoa("proibido", "\"origin\":{},")),
                Arguments.of("system-reminder", daPessoa("<system-reminder>\nproibido\n</system-reminder>", "")),
                Arguments.of("command-name", daPessoa("<command-name>proibido</command-name>", "")),
                Arguments.of("command-message", daPessoa("<command-message>proibido</command-message>", "")),
                Arguments.of("local-command", daPessoa("\n<local-command-stdout>proibido</local-command-stdout>", "")),
                Arguments.of("task-notification", daPessoa("<task-notification>proibido</task-notification>", "")),
                Arguments.of("comando depois do lembrete",
                        daPessoa("<system-reminder>x</system-reminder> <command-name>proibido</command-name>", "")),
                Arguments.of("synthetic", daIa("[{\"type\":\"text\",\"text\":\"proibido\"}]")
                        .replace("\"role\":", "\"model\":\"<synthetic>\",\"role\":")),
                Arguments.of("thinking", daIa("[{\"type\":\"thinking\",\"thinking\":\"proibido\",\"signature\":\"proibido\"}]")),
                Arguments.of("saída de comando", retorno("s1", HORA, "toolu_1", "\"content\":\"proibido\"",
                        "{\"stdout\":\"proibido\",\"stderr\":\"proibido\"}")),
                Arguments.of("conteúdo de arquivo lido", retorno("s1", HORA, "toolu_1",
                        "\"content\":[{\"type\":\"text\",\"text\":\"proibido\"}]", "{\"file\":{\"content\":\"proibido\"}}")),
                Arguments.of("conteúdo de arquivo escrito", uso("s1", LOJA, HORA, "toolu_1", "Write", "content", "proibido")),
                Arguments.of("linha de outro tipo", daPessoa("proibido", "").replace("\"type\":\"user\"", "\"type\":\"summary\"")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foraDaBusca")
    void soGuardaFalaDePessoaEDaIa(String exclusao, String linha) throws Exception {
        escreve("s1.jsonl", linha, mensagem("user", "s1", LOJA, HORA, "u2", "permitido"));

        rodada.executa();

        assertThat(guardadas()).as(exclusao).containsExactly("pessoa: permitido");
        assertThat(busca("texto", "proibido").textos("resultado-da-busca")).isEmpty();
        assertThat(busca("texto", "permitido").textos("trecho")).containsExactly("permitido");
    }

    @Test
    void guardaOTextoDaPessoaEDaIaSemOsLembretes() throws Exception {
        String blocos = """
                [{"type":"thinking","thinking":"hum"},{"type":"text","text":"Vou ver."},\
                {"type":"tool_use","id":"toolu_1","name":"Bash","input":{"command":"ls"}},{"type":"text","text":"Pronto."}]""";
        escreve("s1.jsonl",
                daPessoa("antes<system-reminder>a</system-reminder> meio <system-reminder>b</system-reminder>\n\ndepois",
                        "\"origin\":{\"kind\":\"human\"},\"isMeta\":false,"),
                daIa(blocos),
                mensagem("user", "s1", LOJA, "2026-12-23T14:31:00.000Z", "u3", "o que é <system-reminder> aberto?", "\"origin\":null,"),
                mensagem("user", "s1", LOJA, "2026-12-23T14:32:00.000Z", "u4", "o <command-name> no meio fica"),
                deuCerto("s1", "2026-12-23T14:33:00.000Z", "toolu_1"));

        rodada.executa();

        assertThat(guardadas()).containsExactly("pessoa: antes meio \n\ndepois", "ia: Vou ver.\nPronto.",
                "pessoa: o que é <system-reminder> aberto?", "pessoa: o <command-name> no meio fica");
    }

    @Test
    void mensagemRepetidaEmDoisArquivosApareceUmaVez() throws Exception {
        String linha = mensagem("user", "s1", LOJA, HORA, "u1", "o login falha");
        escreve("a.jsonl", linha, linha);
        rodada.executa();
        escreve("b.jsonl", linha);
        rodada.executa();

        assertThat(busca("texto", "login").textos("quantidade")).containsExactly("1 mensagem encontrada");
    }

    private List<String> guardadas() {
        return banco.sql("SELECT autor || ': ' || texto FROM mensagem ORDER BY instante, id").query(String.class).list();
    }

    private static String daPessoa(String texto, String extra) {
        return mensagem("user", "s1", LOJA, HORA, "u1", texto, extra);
    }

    private static String daIa(String conteudo) {
        return mensagem("assistant", "s1", LOJA, HORA, "a1", "TROCA").replace("\"TROCA\"", conteudo);
    }
}
