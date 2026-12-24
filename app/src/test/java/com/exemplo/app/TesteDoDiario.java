package com.exemplo.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.exemplo.app.service.leitura.Rodada;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

/**
 * A aplicação inteira, num servidor de verdade, com pasta e banco só dos testes, vazios antes de cada um. Quem chama a
 * rodada é o teste.
 */
@SpringBootTest(properties = {"diario.rodada-automatica=false", "server.address=0.0.0.0"},
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(RelogioDeTeste.class)
public abstract class TesteDoDiario {

    private static final Path LUGAR = lugar();
    private static final Pattern COMANDOS = Pattern.compile("Rodou (\\d+) outros? comandos?");
    protected static final Path ENTRADA = LUGAR.resolve("projects");

    @Autowired
    protected MockMvc mvc;

    @LocalServerPort
    protected int porta;

    @Autowired
    protected Rodada rodada;

    @Autowired
    protected RelogioDeTeste relogio;

    @Autowired
    @Qualifier("gravacao")
    protected JdbcClient banco;

    private static Path lugar() {
        try {
            return Files.createTempDirectory(Files.createDirectories(Path.of("target")).toAbsolutePath(), "diario");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void lugarSoDosTestes(DynamicPropertyRegistry propriedades) {
        propriedades.add("PASTA_ENTRADA", ENTRADA::toString);
        propriedades.add("SQLITE_ARQUIVO", () -> LUGAR.resolve("banco/diario.db").toString());
    }

    @BeforeEach
    protected void comecaVazio() throws IOException {
        relogio.volta();
        FileSystemUtils.deleteRecursively(ENTRADA);
        Files.createDirectories(ENTRADA);
        banco.sql("INSERT INTO mensagem_busca (mensagem_busca) VALUES ('delete-all')").update();
        for (String tabela : List.of("mensagem", "resultado", "acao", "sessao", "arquivo_lido")) {
            banco.sql("DELETE FROM " + tabela).update();
        }
        banco.sql("DELETE FROM projeto WHERE pasta <> ''").update();
    }

    protected static Path escreve(String arquivo, String... linhas) throws IOException {
        Path caminho = ENTRADA.resolve(arquivo);
        Files.createDirectories(caminho.getParent());
        return Files.writeString(caminho, String.join("\n", linhas) + "\n");
    }

    protected static void acrescenta(String arquivo, String texto) throws IOException {
        Files.writeString(ENTRADA.resolve(arquivo), texto, StandardOpenOption.APPEND);
    }

    protected String pagina() throws Exception {
        return pagina("/");
    }

    protected String pagina(String endereco) throws Exception {
        return mvc.perform(get(URI.create(endereco)).header("Host", "localhost")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** A página da busca com estes campos, dados em pares: "texto", "login", "projeto", "2". */
    protected PaginaLida busca(String... campos) throws Exception {
        return PaginaLida.de(pagina(enderecoDaBusca(campos)));
    }

    protected static String enderecoDaBusca(String... campos) {
        StringBuilder endereco = new StringBuilder("/busca?");
        for (int i = 0; i < campos.length; i += 2) {
            endereco.append(campos[i]).append('=').append(URLEncoder.encode(campos[i + 1], StandardCharsets.UTF_8)
                    .replace("+", "%20")).append('&');
        }
        return endereco.toString();
    }

    protected PaginaLida dia(String data) throws Exception {
        return PaginaLida.de(pagina("/?dia=" + data));
    }

    /** Todas as páginas que mostram algo dos registros: cada dia, os detalhes de cada linha e cada conversa inteira. */
    protected List<String> paginas() throws Exception {
        List<String> paginas = new ArrayList<>(List.of(pagina()));
        for (String data : diasComAcoes()) {
            paginas.add(pagina("/?dia=" + data));
            for (PaginaLida.Link aviso : dia(data).avisos()) {
                paginas.add(pagina(aviso.endereco()));
            }
            for (PaginaLida.Bloco bloco : dia(data).blocos()) {
                for (PaginaLida.Link linha : bloco.linhas()) {
                    paginas.add(pagina(linha.endereco()));
                }
                for (PaginaLida.Link fora : bloco.fora()) {
                    paginas.add(pagina(fora.endereco()));
                }
            }
        }
        for (String conversa : banco.sql("""
                SELECT '/conversa?antes=9999&depois=9999&sessao=' || sessao.codigo || '&mensagem=' || min(mensagem.codigo)
                FROM mensagem JOIN sessao ON sessao.id = mensagem.sessao GROUP BY sessao.id
                """).query(String.class).list()) {
            paginas.add(pagina(conversa));
        }
        return paginas;
    }

    protected RespostaDoMcp mcp(String ferramenta, String... argumentos) throws IOException {
        return RespostaDoMcp.de(porta, ferramenta, argumentos);
    }

    /** O que o servidor MCP mostra dos registros: cada dia e todas as mensagens guardadas, uma a uma. */
    protected List<String> saidasDoMcp() throws IOException {
        List<String> saidas = new ArrayList<>();
        for (String data : diasComAcoes()) {
            saidas.add(mcp("resumo_do_dia", "data", data).corpo());
        }
        for (Map<String, Object> mensagem : banco.sql("""
                SELECT sessao.codigo AS sessao, mensagem.codigo FROM mensagem JOIN sessao ON sessao.id = mensagem.sessao
                """).query().listOfRows()) {
            RespostaDoMcp resposta = mcp("abrir_conversa", "sessao", (String) mensagem.get("sessao"), "mensagem",
                    (String) mensagem.get("codigo"));
            assertThat(resposta.erro()).isFalse();
            saidas.add(resposta.corpo());
        }
        return saidas;
    }

    /** Do mais novo para o mais antigo. */
    private List<String> diasComAcoes() {
        return banco.sql("SELECT instante FROM acao ORDER BY instante DESC").query(Long.class).list().stream()
                .map(instante -> LocalDate.ofInstant(Instant.ofEpochMilli(instante), relogio.getZone()).toString())
                .distinct().toList();
    }

    /** O arquivo do banco e os que o SQLite põe ao lado dele. */
    protected static List<Path> arquivosDoBanco() throws IOException {
        try (Stream<Path> arquivos = Files.list(LUGAR.resolve("banco"))) {
            return arquivos.filter(Files::isRegularFile).toList();
        }
    }

    /** Um pedido pela rede, com os cabeçalhos exatamente como escritos aqui: "Host: localhost". */
    protected Resposta pede(String metodo, String caminho, String... cabecalhos) throws IOException {
        return Resposta.de(porta, metodo, caminho, cabecalhos);
    }

    /** Quantos comandos cada projeto teve, somando as páginas de todos os dias: "loja-api 3 ações". */
    protected List<String> projetosNaPagina() throws Exception {
        Map<String, Integer> acoes = new LinkedHashMap<>();
        Map<String, String> nomes = new HashMap<>();
        for (String data : diasComAcoes()) {
            for (PaginaLida.Bloco bloco : dia(data).blocos()) {
                Matcher comandos = COMANDOS.matcher(String.join("; ", bloco.frases()));
                assertThat(comandos.matches()).as("%s", bloco).isTrue();
                // Dois projetos podem ter o mesmo nome na página: o endereço dos detalhes diz qual é qual.
                String projeto = bloco.linhas().getFirst().endereco().replaceAll(".*projeto=(\\d+).*", "$1");
                nomes.put(projeto, bloco.projeto());
                acoes.merge(projeto, Integer.parseInt(comandos.group(1)), Integer::sum);
            }
        }
        return acoes.entrySet().stream().map(total -> nomes.get(total.getKey()) + " " + total.getValue()
                + (total.getValue() == 1 ? " ação" : " ações")).toList();
    }
}
