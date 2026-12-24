package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.comBlocos;
import static com.exemplo.app.Linhas.criou;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.edicao;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.gravacao;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.retorno;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** "Merece atenção": instalar algo novo e terminar com testes falhando. */
class AvisosDeInstalarETestarTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final String MAPSTRUCT = "<dependency>\n  <groupId>org.mapstruct</groupId>\n  <artifactId>mapstruct</artifactId>\n"
            + "  <version>1.6.3</version>\n</dependency>\n";
    private static final String JUNIT = "<dependency><groupId>junit</groupId><artifactId>junit</artifactId><version>4</version></dependency>\n";

    private final List<String> linhas = new ArrayList<>();
    private int acoes;

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {"npm install zod # zod", "npm i -D @tipos/node@22 # @tipos/node", "pnpm --filter web add zod@^3 # zod",
            "yarn add 'zod@^3' # zod", "pip install 'uvicorn[standard]>=0.30' # uvicorn", "python3 -m pip install -i https://a.io x==1.2 # x",
            "uv add httpx # httpx", "uv pip install httpx # httpx", "cargo add serde --features derive # serde", "cargo install ripgrep # ripgrep",
            "go get exemplo.com/x@latest # exemplo.com/x", "go install exemplo.com/x@v1 # exemplo.com/x", "gem install rails -v 8 # rails",
            "brew install --cask docker # docker", "sudo apt-get install -y -t trixie jq # jq", "apt install jq=1.7 # jq"})
    void avisaQuandoInstalouPacoteComNome(String comando, String pacote) throws Exception {
        bash(comando, "certo");
        assertThat(avisos()).containsExactly("loja-api: instalou " + pacote + " às 14h00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"npm install", "npm ci", "npm install --prefix app", "npm i -D", "pnpm install", "yarn install", "pip install -r requisitos.txt",
            "pip install -e .", "pip install .", "go get ./...", "go install ./cmd/x", "cargo install --path .", "npm i ../lib", "npm i $PACOTE",
            "mvn install", "echo 'npm i zod'", "npm uninstall zod"})
    void naoAvisaSemNomeDePacote(String comando) throws Exception {
        bash(comando, "certo");
        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
            "build.gradle     # implementation 'org.mapstruct:mapstruct:1.6.3'                          # org.mapstruct:mapstruct",
            "build.gradle     # testImplementation \"a.b:c:$versao\"                                    # a.b:c",
            "build.gradle     # implementation group: 'a.b', name: 'c', version: '1'                    # a.b:c",
            "build.gradle     # dependencies { runtimeOnly 'a.b:c' }                                    # a.b:c",
            "build.gradle     # implementation platform('a.b:bom:1')                                    # a.b:bom",
            "build.gradle.kts # implementation(\"org.mapstruct:mapstruct:1.6.3\")                       # org.mapstruct:mapstruct",
            "build.gradle.kts # compileOnlyApi(libs.mapstruct.core)                                     # libs.mapstruct.core",
            "build.gradle.kts # testImplementation(kotlin(\"test\"))                                    # kotlin:test",
            "build.gradle.kts # implementation(platform(\"a.b:bom:1\"))                                 # a.b:bom"})
    void editQueAcrescentaDependenciaNoGradleAvisa(String arquivo, String linha, String nome) throws Exception {
        edit(arquivo, "dependencies {\n", "dependencies {\n    " + linha + "\n", "certo");
        assertThat(avisos()).containsExactly("loja-api: instalou " + nome + " às 14h00");

        comecaVazio();
        linhas.clear();
        write(arquivo, "plugins { id 'java' }\ndependencies {\n    " + linha + "\n}\n", "criou");
        assertThat(avisos()).containsExactly("loja-api: instalou " + nome + " às 14h01");
    }

    @Test
    void editQueAcrescentaDependenciaNoPomAvisa() throws Exception {
        edit("pom.xml", "</dependencies>", MAPSTRUCT + "</dependencies>", "certo");
        assertThat(avisos()).containsExactly("loja-api: instalou org.mapstruct:mapstruct às 14h00");
        assertThat(detalhes().textos("item", "alvo")).containsExactly(List.of("org.mapstruct:mapstruct"));
        assertThat(detalhes().textos("acao")).containsExactly("14:00 alterou " + LOJA + "/pom.xml sucesso");
    }

    /** A edição pode começar ou acabar no meio de uma dependência que já estava lá. */
    @Test
    void editCortadoNoMeioDeUmaDependenciaSoAvisaDaNova() throws Exception {
        String velha = "<groupId>a</groupId>\n<artifactId>velha</artifactId>";
        String nova = "<groupId>a</groupId>\n<artifactId>nova</artifactId>";
        String entre = "\n</dependency>\n<dependency>\n";
        for (String depois : List.of(velha + entre + nova, nova + entre + velha)) {
            comecaVazio();
            linhas.clear();
            edit("pom.xml", velha, depois, "certo");
            assertThat(avisos()).as(depois).hasSize(1).first().asString().contains("instalou a:nova às");
        }
    }

    @Test
    void multiEditTambemAvisa() throws Exception {
        linhas.add(comBlocos("s1", LOJA, hora(0), false, List.of("""
                {"type":"tool_use","id":"toolu_m","name":"MultiEdit","input":{"file_path":"build.gradle","edits":[
                {"old_string":"a","new_string":"b"},{"old_string":"}","new_string":"  api 'a.b:c:1'}"}]}}""".replace("\n", ""))));
        assertThat(avisos()).containsExactly("loja-api: instalou a.b:c às 14h00");
    }

    @Test
    void mudancaQueNaoAcrescentaDependenciaNaoAvisa() throws Exception {
        edit("pom.xml", JUNIT, JUNIT.replace("4", "5"), "certo");
        edit("pom.xml", MAPSTRUCT + JUNIT, JUNIT, "certo");
        edit("pom.xml", "<java.version>21</java.version>", "<java.version>25</java.version>", "certo");
        edit("pom.xml", "<plugins>", "<plugins><plugin><groupId>a</groupId><artifactId>plugin</artifactId></plugin>", "certo");
        edit("pom.xml", "</dependencies>", "<!-- " + MAPSTRUCT + " --></dependencies>", "certo");
        edit("pom.xml", JUNIT, JUNIT.replace("</dependency>", "<exclusions><exclusion><groupId>x</groupId><artifactId>y</artifactId></exclusion>"
                + "</exclusions></dependency>"), "certo");
        for (String gradle : List.of("build.gradle", "build.gradle.kts")) {
            edit(gradle, "implementation(\"a.b:c:1\")", "implementation(\"a.b:c:2\")", "certo");
            edit(gradle, "x", "// implementation(\"a.b:c:2\")\nversion = \"a.b:c:2\"\nimplementation(project(\":nucleo\"))", "certo");
            edit(gradle, "x", "/*\nimplementation(\"a.b:c:2\")\n*/\n", "certo");
        }
        edit("outro.xml", "x", MAPSTRUCT, "certo");
        edit("leia.md", "x", "implementation 'a.b:c:1'", "certo");

        assertThat(dia(DIA).texto()).contains("Alterou 5 arquivos").doesNotContain("atenção");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pom.xml", "build.gradle", "build.gradle.kts"})
    void writeSoAvisaSeCriouOArquivo(String arquivo) throws Exception {
        String conteudo = arquivo.equals("pom.xml") ? "<project><artifactId>loja</artifactId><dependencies>" + MAPSTRUCT + JUNIT + "</dependencies></project>"
                : "dependencies {\n  implementation(\"org.mapstruct:mapstruct:1\")\n  testImplementation(\"junit:junit:4\")\n}";
        write(arquivo, conteudo, "certo");
        write(arquivo, conteudo, "falhou");
        write(arquivo, conteudo, "nada");
        assertThat(dia(DIA).texto()).doesNotContain("atenção");

        write(arquivo, conteudo, "criou");
        assertThat(avisos()).containsExactly("loja-api: instalou 2 pacotes, o último às 14h03");
        assertThat(detalhes().textos("quantidade")).containsExactly("2 pacotes");
        assertThat(detalhes().textos("acao")).containsOnly("14:03 criou " + LOJA + "/" + arquivo + " sucesso").hasSize(2);
    }

    @Test
    void instalarNoSingularNoPluralEComFalha() throws Exception {
        edit("pom.xml", "x", MAPSTRUCT, "falhou");
        assertThat(avisos()).containsExactly("loja-api: instalou org.mapstruct:mapstruct às 14h00 (falhou)");
        assertThat(detalhes().textos("acao")).containsExactly("14:00 alterou " + LOJA + "/pom.xml falha");

        bash("npm i zod react", "falhou");
        assertThat(avisos()).containsExactly("loja-api: instalou 3 pacotes, o último às 14h01 (falhou)");

        bash("npm i zod", "certo");
        assertThat(avisos()).containsExactly("loja-api: instalou 3 pacotes, o último às 14h02");
    }

    @Test
    void terminouComTestesFalhandoAbreSoAUltimaExecucao() throws Exception {
        bash("mvn test", "falhou");
        bash("mvn test", "falhou");
        bash("ls", "certo");
        assertThat(avisos()).containsExactly("loja-api: terminou com testes falhando às 14h01");
        assertThat(detalhes().textos("quantidade")).containsExactly("1 sessão");
        assertThat(detalhes().textos("acao")).containsExactly("14:01 rodou testes mvn test falha");

        linhas.add(uso("s2", LOJA, DIA + "T15:10:00.000Z", "toolu_s2", "Bash", "command", "npm test"));
        linhas.add(falhou("s2", DIA + "T15:10:00.000Z", "toolu_s2"));
        assertThat(avisos()).containsExactly("loja-api: terminou 2 sessões com testes falhando, a última às 15h10");
        assertThat(detalhes().textos("quantidade")).containsExactly("2 sessões");
        assertThat(detalhes().textos("acao")).hasSize(2);
    }

    @Test
    void naoAvisaSeDepoisPassouOuSeOUltimoResultadoEDesconhecido() throws Exception {
        for (String ultimo : List.of("certo", "nada", "segundo plano")) {
            comecaVazio();
            linhas.clear();
            bash("mvn test", "falhou");
            bash("mvn test", ultimo);
            assertThat(dia(DIA).texto()).as(ultimo).doesNotContain("atenção");
        }
        comecaVazio();
        linhas.clear();
        bash("mvn test", "falhou");
        bash("mvn test | tail", "certo");
        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @Test
    void execucaoRecusadaNaoContaComoAUltima() throws Exception {
        bash("mvn test", "falhou");
        bash("mvn test", "recusada");
        assertThat(avisos()).containsExactly("loja-api: terminou com testes falhando às 14h00");

        bash("mvn test", "certo");
        bash("mvn test", "recusada");
        assertThat(avisos()).isEmpty();
    }

    @Test
    void valeOResultadoDosTestesENaoODoComandoQueOEsconde() throws Exception {
        linhas.add(uso("s1", LOJA, hora(0), "toolu_a", "Bash", "command", "mvn test | tail"));
        linhas.add(retorno("s1", hora(0), "toolu_a", "\"content\":\"Tests run: 2, Failures: 1, Errors: 0, Skipped: 0\"", null));
        assertThat(avisos()).containsExactly("loja-api: terminou com testes falhando às 14h00");
    }

    @Test
    void oAvisoDeTestesApareceNoDiaDaUltimaExecucao() throws Exception {
        relogio.marca(relogio.instant(), ZoneId.of("America/Sao_Paulo"));
        // 23h50 do dia 22 e 0h10 do dia 23, na hora de São Paulo.
        linhas.add(uso("s1", LOJA, "2026-12-23T02:50:00.000Z", "toolu_a", "Bash", "command", "mvn test"));
        linhas.add(falhou("s1", "2026-12-23T02:51:00.000Z", "toolu_a"));
        assertThat(avisosEm("2026-12-22")).containsExactly("loja-api: terminou com testes falhando às 23h50");
        assertThat(avisosEm(DIA)).isEmpty();

        linhas.add(uso("s1", LOJA, "2026-12-23T03:10:00.000Z", "toolu_b", "Bash", "command", "mvn test"));
        linhas.add(falhou("s1", "2026-12-23T03:11:00.000Z", "toolu_b"));
        assertThat(avisosEm("2026-12-22")).isEmpty();
        assertThat(avisosEm(DIA)).containsExactly("loja-api: terminou com testes falhando à 0h10");

        linhas.add(uso("s1", LOJA, "2026-12-23T03:20:00.000Z", "toolu_c", "Bash", "command", "mvn test"));
        linhas.add(deuCerto("s1", "2026-12-23T03:21:00.000Z", "toolu_c"));
        assertThat(avisosEm("2026-12-22")).isEmpty();
        assertThat(avisosEm(DIA)).isEmpty();
    }

    @Test
    void osQuatroAvisosSaemNaMesmaOrdem() throws Exception {
        bash("mvn test; cat .env; npm i zod && rm /tmp/x && mvn test", "falhou");

        assertThat(avisos()).containsExactly("loja-api: apagou /tmp/x, fora do projeto, às 14h00 (falhou)",
                "loja-api: instalou zod às 14h00 (falhou)", "loja-api: leu o arquivo .env às 14h00 (falhou)");
        bash("mvn test", "falhou");
        assertThat(avisos()).hasSize(4).last().isEqualTo("loja-api: terminou com testes falhando às 14h01");
    }

    /** Textos feitos para travar são lidos de uma vez só. */
    @Test
    void arquivoDeDependenciasEnormeNaoTrava() throws Exception {
        long inicio = System.nanoTime();
        for (String pedaco : List.of("<dependency>", "<artifactId>", "<!--", "</dependency><artifactId>a", "{", "implementation(", "/*\n", "\n", " ",
                "implementation 'a:", "group: 'a', ", "libs.a")) {
            edit("pom.xml", "", pedaco.repeat(100_000), "nada");
            edit("build.gradle", "", pedaco.repeat(100_000), "nada");
        }
        assertThat(System.nanoTime() - inicio).isLessThan(60_000_000_000L);
    }

    private PaginaLida detalhes() throws Exception {
        return PaginaLida.de(pagina(dia(DIA).avisos().getFirst().endereco()));
    }

    private List<String> avisos() throws Exception {
        return avisosEm(DIA);
    }

    private List<String> avisosEm(String dia) throws Exception {
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
        return dia(dia).avisos().stream().map(PaginaLida.Link::texto).toList();
    }

    private static String hora(int minuto) {
        return DIA + "T14:%02d:00.000Z".formatted(minuto);
    }

    private void bash(String comando, String resultado) throws Exception {
        String codigo = codigo();
        linhas.add(uso("s1", LOJA, hora(acoes), codigo, "Bash", "command", comando));
        termina(codigo, resultado);
    }

    private void edit(String arquivo, String antes, String depois, String resultado) throws Exception {
        String codigo = codigo();
        linhas.add(comBlocos("s1", LOJA, hora(acoes), false, List.of(edicao(codigo, arquivo, antes, depois))));
        termina(codigo, resultado);
    }

    private void write(String arquivo, String conteudo, String resultado) throws Exception {
        String codigo = codigo();
        linhas.add(comBlocos("s1", LOJA, hora(acoes), false, List.of(gravacao(codigo, arquivo, conteudo))));
        termina(codigo, resultado);
    }

    private String codigo() {
        return "toolu_%04d".formatted(acoes);
    }

    private void termina(String codigo, String resultado) throws Exception {
        switch (resultado) {
            case "certo" -> linhas.add(deuCerto("s1", hora(acoes), codigo));
            case "criou" -> linhas.add(criou("s1", hora(acoes), codigo));
            case "falhou" -> linhas.add(falhou("s1", hora(acoes), codigo));
            case "recusada" -> linhas.add(recusada("s1", hora(acoes), codigo));
            case "segundo plano" -> linhas.add(retorno("s1", hora(acoes), codigo, "\"content\":\"ok\"", "{\"backgroundTaskId\":\"b1\"}"));
            default -> { }
        }
        acoes++;
        avisos();
    }
}
