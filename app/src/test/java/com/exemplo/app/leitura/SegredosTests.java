package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.edicao;
import static com.exemplo.app.Linhas.mensagem;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.exemplo.app.RespostaDoMcp;
import com.exemplo.app.TesteDoDiario;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class SegredosTests extends TesteDoDiario {

    private static final int SORTEIOS = 960;
    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final String HORA = "2026-12-23T14:30:00.000Z";
    private static final String LOJA = "/home/ana/loja-api";

    /** As formas da seção 4.3 do SPEC. */
    private static final List<UnaryOperator<String>> FORMAS = List.of(
            s -> "DB_PASSWORD=" + s, s -> "senha: " + s, s -> "token=\"" + s + "\"", s -> "{\"password\": \"" + s + "\"}",
            s -> "--password " + s, s -> "--token=" + s, s -> "curl -" + "u ana:" + s + " x", s -> "Authorization: Bearer " + s,
            s -> "Authorization: Basic " + s, s -> "https://ana:" + s + "@servidor", s -> "postgresql://ana:" + s + "@servidor",
            s -> "sk" + "-" + s, s -> "gh" + "p_" + s, s -> "gh" + "o_" + s, s -> "gh" + "s_" + s, s -> "github_" + "pat_" + s,
            s -> "gl" + "pat-" + s, s -> "np" + "m_" + s, s -> "AK" + "IA" + s.toUpperCase(), s -> "AI" + "za" + s,
            s -> "xox" + "b-" + s, s -> "xox" + "p-" + s, s -> "ey" + "J" + s + ".ey" + "J" + s + "." + s,
            s -> "-".repeat(5) + "BEGIN PRIVATE" + " KEY" + "-".repeat(5) + "\n" + s + "\n" + s);

    /** Onde o segredo aparece numa linha do registro. */
    private static final List<Lugar> LUGARES = List.of(
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Bash", "command", texto),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Bash", "command", "cat > a <<'FIM'\n" + texto + "\nFIM"),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Bash", "command", "echo '" + texto + "' && ls; " + texto),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Write", "file_path", LOJA + "/" + texto),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "NotebookEdit", "notebook_path", texto),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "WebFetch", "url", "https://x.exemplo/?" + texto),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, texto, "x", texto),
            (sessao, codigo, texto) -> uso(sessao, "/home/ana/" + texto + "/loja", HORA, codigo, "Bash", "command", "ls"),
            (sessao, codigo, texto) -> uso(sessao, "/home/ana/" + texto, HORA, codigo, "Bash", "command", "rm -rf ../x/\"" + texto + "\"/y ../z"),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Bash", "command", "cat ~/" + texto + "/.env '" + texto + ".pem'"),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Read", "file_path", "/x/" + texto + "/.env"),
            (sessao, codigo, texto) -> uso(sessao, LOJA, HORA, codigo, "Bash", "command", "npm i zod '" + texto + "' " + texto),
            (sessao, codigo, texto) -> comBlocos(sessao, LOJA, HORA, false, List.of(edicao(codigo, "pom.xml", "",
                    "<dependency><groupId>a</groupId><artifactId>" + texto + "</artifactId></dependency>"))),
            (sessao, codigo, texto) -> comBlocos(sessao, LOJA, HORA, false, List.of(edicao(codigo, "build.gradle", "",
                    "implementation 'a:" + texto + ":1'\napi \"a:b:" + texto + "\""))),
            (sessao, codigo, texto) -> mensagem("user", sessao, LOJA, HORA, codigo, "ajude aqui: " + texto),
            (sessao, codigo, texto) -> mensagem("assistant", sessao, LOJA, HORA, codigo, "Rode `" + texto + "` agora"));

    private interface Lugar {
        String linha(String sessao, String codigo, String texto);
    }

    @Test
    void segredoSorteadoNaoChegaANenhumaSaida(CapturedOutput saida) throws Exception {
        long semente = System.nanoTime();
        Random acaso = new Random(semente);
        List<String> segredos = new ArrayList<>();
        List<String> linhas = new ArrayList<>();
        for (int i = 0; i < SORTEIOS; i++) {
            String segredo = sorteia(acaso);
            segredos.add(segredo);
            // Todas as formas passam por todos os lugares; só o segredo é sorteado.
            String texto = FORMAS.get(i % FORMAS.size()).apply(segredo);
            linhas.add(LUGARES.get(i / FORMAS.size() % LUGARES.size()).linha("s" + i, "toolu_" + i, texto));
        }
        escreve("token=" + segredos.getFirst() + ".jsonl", linhas.toArray(String[]::new));
        acrescenta("token=" + segredos.getFirst() + ".jsonl", "linha estragada\n");

        rodada.executa();

        assertThat(banco.sql("SELECT (SELECT count(*) FROM acao) + (SELECT count(*) FROM mensagem)").query(Integer.class).single())
                .isEqualTo(SORTEIOS);
        assertThat(banco.sql("SELECT count(*) FROM mensagem").query(Integer.class).single()).isGreaterThan(FORMAS.size());
        StringBuilder tudo = new StringBuilder(saida.getAll());
        for (Path arquivo : arquivosDoBanco()) {
            tudo.append(new String(Files.readAllBytes(arquivo), StandardCharsets.ISO_8859_1));
        }
        paginas().forEach(tudo::append);
        assertThat(saidasDoMcp()).hasSizeGreaterThan(FORMAS.size()).allSatisfy(tudo::append);
        for (String segredo : segredos) {
            assertThat(busca("texto", segredo).textos("resultado-da-busca")).as("semente %d", semente).isEmpty();
            assertThat(mcp("buscar_conversas", "palavras", segredo).texto()).as("semente %d", semente)
                    .contains("Nenhuma mensagem encontrada");
        }
        for (String palavra : List.of("oculto", "ajude", "rode")) {
            RespostaDoMcp achadas = mcp("buscar_conversas", "palavras", palavra);
            assertThat(achadas.partes("Data: ")).as(palavra).hasSize(10);
            tudo.append(achadas.corpo());
        }
        // O índice da busca guarda as palavras em minúsculas.
        String emMinusculas = tudo.toString().toLowerCase(Locale.ROOT);
        String saidas = tudo.toString();
        assertThat(saidas).contains("arquivo token_[OCULTO]", "[OCULTO]");
        for (int i = 0; i < SORTEIOS; i++) {
            assertThat(emMinusculas.contains(segredos.get(i).toLowerCase(Locale.ROOT)))
                    .as("semente %d, linha %s", semente, linhas.get(i)).isFalse();
        }
    }

    /** Comandos em que a revisão de segurança achou vazamento. */
    @ParameterizedTest
    @ValueSource(strings = {"echo '{\"token.github\": \"V\"}'", "echo 'password.prod: V'",
            "curl -d \"usa docker para subir\" -u ana:V https://api.exemplo", "sh -c \"curl -u \\\"ana:V\\\" https://api.exemplo\"",
            "cat <<'EOF'\n{\n  \"tokens\": [\n    \"V\"\n  ]\n}\nEOF", "echo '{\"tokens\": [\"a]b\", \"V\"]}'",
            "DB_PASSWORD={!@#V} npm start", "curl https://ana:/V@servidor/api", "psql postgresql://ana:?V@servidor/loja",
            "psql postgresql://ana:123/V@servidor:5432/loja", "curl 'https://ana:abc\"V@servidor'",
            "psql \"postgresql://ana:abc'V@servidor/loja\"", "curl -4u ana:V https://api.exemplo",
            "curl \"-u\" \"ana:V\" https://api.exemplo", "curl -d \"x\\\\\" -d \";docker \" -u ana:V https://api.exemplo",
            "curl -d 'x\\' -d ';docker ' -u ana:V https://api.exemplo", "mysql \"--password\" \"V\" loja",
            "echo '{\"tokens\": [null, \"V\"]}'", "echo '{\"tokens\": [123, \"V\"]}'", "password=\"abc\"\\$V ls",
            "echo jwt-ey" + "JhbGci.ey" + "JzdWIi.V", "echo np" + "m_V_backup",
            "psql postgresql://ana.silva:1234/V@db.exemplo:5432/loja", "curl https://ana.silva:8080/V@api.exemplo/v1",
            "curl https://ana:1234/V@servidor/api", "curl https://ana:8080/V@10.0.0.5/api",
            "docker run --env=\"DB_PASSWORD=abc V\" app", "kubectl create secret generic s --from-literal=\"password=abc V\"",
            "curl --header=\"X-Api-Key: abc V\" https://api.exemplo", "curl -H \"Authorization: Bearer abc&x=V\" https://api.exemplo",
            "docker run -e \"DB_PASSWORD=abc&x=V\" app", "mysql \"--password=abc&x=V\" loja", "TOKENS=(\"V\" \"Outro88xyz\"); echo V",
            "tokens = {\"V\", \"Outro88xyz\"}; echo V", "cat <<'EOF'\npassword:\n  \"V\"\nEOF", "cat <<'EOF'\npassword:\n  V\nEOF",
            "cat <<'EOF'\npassword: | # segredo\n  V\nEOF", "- --password\n- V", "[\n  \"Authorization\",\n  \"Bearer V\"\n]",
            "cat <<'EOF'\n\"tokens\":\n  - \"V\"\n  - \"Outro88xyz\"\nEOF", "cat <<'EOF'\n'tokens':\n  - 'V'\n  - 'Outro88xyz'\nEOF",
            "cat <<'EOF'\n\"password\": |\n  \"V\"\nEOF", "cat <<'EOF'\n- \"DB_PASSWORD\"=abc \"V\"\nEOF",
            "DB_PASSWORD={abc}&V npm start", "DB_PASSWORD=(abc);V npm start", "DB_PASSWORD={sha256}:V npm start",
            "DB_PASSWORD=[abc].V npm start", "DB_PASSWORD={abc}\"V\" npm start", "cat <<'EOF'\npassword:\n# comentario\n  V\nEOF",
            "cat <<'EOF'\npassword: !!str V\nEOF", "cat <<'EOF'\npassword: &pw V\nEOF"})
    void segredoEmComandoNaoChegaAoBancoNemAPagina(String comando) throws Exception {
        String segredo = "Inventado" + "91abc";
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", comando.replace("V", segredo)));

        rodada.executa();

        assertThat(banco.sql("SELECT detalhe FROM acao").query(String.class).single()).contains("[OCULTO]");
        for (Path arquivo : arquivosDoBanco()) {
            assertThat(new String(Files.readAllBytes(arquivo), StandardCharsets.ISO_8859_1).contains(segredo)).isFalse();
        }
        assertThat(paginas()).noneMatch(pagina -> pagina.contains(segredo));
        assertThat(saidasDoMcp()).isNotEmpty().noneMatch(saida -> saida.contains(segredo));
    }

    @Test
    void comandoComecadoPorEsquemaESegredoSemFimNaoImpedeALeituraDoArquivo() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "echo antes"),
                uso("s1", LOJA, HORA, "toolu_2", "Bash", "command", "token authorization: ab;cd"),
                uso("s1", LOJA, HORA, "toolu_3", "Bash", "command", "echo depois"));

        rodada.executa();

        assertThat(banco.sql("SELECT detalhe FROM acao ORDER BY codigo").query(String.class).list())
                .containsExactly("echo antes", "[OCULTO]", "echo depois");
    }

    /** Há chaves que só se reconhecem pelas maiúsculas, e o servidor é guardado em minúsculas. */
    @Test
    void chaveNoNomeDoServidorNaoChegaAoBanco() throws Exception {
        String segredo = "AK" + "IAINVENTADO77XYZ";
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "WebFetch", "url", "https://" + segredo + ".Exemplo.com/x"));

        rodada.executa();

        assertThat(banco.sql("SELECT detalhe FROM acao").query(String.class).single()).isEqualTo("[OCULTO].exemplo.com");
        assertThat(paginas()).noneMatch(pagina -> pagina.toLowerCase().contains(segredo.toLowerCase()));
    }

    @Test
    void oDetalheEGuardadoJaSemSegredo() throws Exception {
        escreve("s1.jsonl",
                uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", "mysql --password ana /home/ana"),
                uso("s1", LOJA, HORA, "toolu_2", "Write", "file_path", LOJA + "/src/Token.java"),
                uso("s1", LOJA, HORA, "toolu_3", "Task", "prompt", "Ache quem usa Token"),
                uso("s1", LOJA, HORA, "toolu_4", "NotebookEdit", "notebook_path", LOJA + "/a.ipynb"));

        rodada.executa();

        assertThat(banco.sql("SELECT detalhe FROM acao ORDER BY codigo").query(String.class).list()).containsExactly(
                "mysql --password [OCULTO] /home/ana", LOJA + "/src/Token.java", "Task", LOJA + "/a.ipynb");
    }

    @Test
    void pastaDeProjetoComSegredoNoUltimoNomeApareceComOculto() throws Exception {
        String segredo = "Inventado" + "88abc";
        escreve("ultimo.jsonl", uso("s1", "/home/ana/token=" + segredo, HORA, "toolu_1", "Bash", "command", "ls"));

        rodada.executa();

        String html = String.join("\n", paginas());
        assertThat(html).contains("token=[OCULTO]").doesNotContain(segredo);
    }

    @Test
    void segredoNoNomeDoRegistroNaoApareceNoLog(CapturedOutput saida) throws Exception {
        String segredo = "Inventado" + "77xyz";
        Path fechado = escreve("senha=" + segredo + ".jsonl", acoes("s1", LOJA, HORA, "toolu_1"));
        Files.setPosixFilePermissions(fechado, PosixFilePermissions.fromString("---------"));
        assumeFalse(Files.isReadable(fechado), "o root abre tudo");

        rodada.executa();

        assertThat(saida).contains("O arquivo senha_[OCULTO] fica para a próxima rodada").doesNotContain(segredo);
    }

    private static String sorteia(Random acaso) {
        StringBuilder segredo = new StringBuilder("Z9");
        while (segredo.length() < 16) {
            segredo.append(LETRAS.charAt(acaso.nextInt(LETRAS.length())));
        }
        return segredo.toString();
    }
}
