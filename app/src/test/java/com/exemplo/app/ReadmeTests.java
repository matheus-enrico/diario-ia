package com.exemplo.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** O que o README manda digitar é o que o programa tem: porta, variáveis, pastas, comandos e ferramentas. */
class ReadmeTests extends TesteDoDiario {

    private static final Pattern VARIAVEL = Pattern.compile("\\b[A-Z]+_[A-Z]+\\b");
    private static final Pattern PADRAO = Pattern.compile("\\$\\{([A-Z_]+):(.*)}");
    private static final Pattern PORTA = Pattern.compile("(?:localhost:|127\\.0\\.0\\.1:|SERVER_PORT=)(\\d+)");
    private static final Pattern COMANDOS = Pattern.compile("(?ms)^```sh\\n(.*?)^```");
    private static final String MONTADO = "target/%s-%s.jar";

    @Test
    void variaveisEValoresPadraoSaoOsDoPrograma() throws Exception {
        List<String[]> doPrograma = PADRAO.matcher(Files.readString(Path.of("src/main/resources/application.properties"))).results()
                .map(achado -> new String[] {achado.group(1), achado.group(2).replace("${user.home}", "~")}).toList();

        assertThat(VARIAVEL.matcher(readme()).results().map(achado -> achado.group()).collect(Collectors.toSet()))
                .containsExactlyInAnyOrderElementsOf(doPrograma.stream().map(par -> par[0]).toList());
        for (String[] par : doPrograma) {
            assertThat(readme()).contains("| `" + par[0] + "` | `" + par[1] + "` |");
        }
        // 8080 é a do programa; 8081, a que o README ensina a escolher.
        assertThat(PORTA.matcher(readme()).results().map(achado -> achado.group(1)).collect(Collectors.toSet()))
                .containsExactlyInAnyOrder("8080", "8081");
    }

    @Test
    void comandosUsamOQueExisteNoProjeto() throws Exception {
        String pom = Files.readString(Path.of("pom.xml"));
        // O pom começa pelo projeto pai, que também tem artifactId e version.
        String daqui = pom.substring(pom.indexOf("</parent>"));
        String montado = MONTADO.formatted(campo(daqui, "artifactId"), campo(daqui, "version"));
        List<String> comandos = COMANDOS.matcher(readme()).results().flatMap(bloco -> bloco.group(1).lines()).toList();

        assertThat(comandos).contains("./mvnw -DskipTests package", "java -jar " + montado,
                "PASTA_ENTRADA=../entrada SQLITE_ARQUIVO=\"$HOME/diario-exemplo/diario.db\" SERVER_PORT=8081 java -jar " + montado,
                "claude mcp add --transport http --scope user diario http://127.0.0.1:8080/mcp", "rm -r \"$HOME/.diario\"");
        assertThat(comandos).filteredOn(comando -> comando.contains("java -jar")).allMatch(comando -> comando.endsWith("java -jar " + montado));
        assertThat(comandos).allMatch(comando -> comando.matches("([A-Z_]+=\\S+ )*(git|cd|\\./mvnw|java|claude|rm) .*"));
        assertThat(Path.of("mvnw")).isExecutable();
        assertThat(Path.of("../entrada")).isDirectory();
        assertThat(readme()).contains("Java " + campo(pom, "java.version") + " (JDK)");
    }

    @Test
    void ferramentasDoMcpSaoAsDoPrograma() throws Exception {
        String lista = RespostaDoMcp.crua(porta, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}").corpo();

        Set<String> doReadme = Pattern.compile("(?m)^\\| `([a-z_]+)` \\|").matcher(readme()).results().map(achado -> achado.group(1))
                .collect(Collectors.toSet());
        assertThat(Pattern.compile("\"name\":\"([a-z_]+)\"").matcher(lista).results().map(achado -> achado.group(1))
                .collect(Collectors.toSet())).isEqualTo(doReadme).hasSize(3);
    }

    private static String readme() throws IOException {
        return Files.readString(Path.of("../README.md"));
    }

    private static String campo(String pom, String nome) {
        return pom.split("<" + nome + ">", 2)[1].split("<", 2)[0];
    }
}
