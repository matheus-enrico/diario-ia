package com.exemplo.app;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.exemplo.app.service.leitura.Rodada;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** A aplicação inteira com pasta e banco só dos testes, vazios antes de cada um. Quem chama a rodada é o teste. */
@SpringBootTest(properties = "diario.rodada-automatica=false")
@AutoConfigureMockMvc
public abstract class TesteDoDiario {

    private static final Path LUGAR = lugar();
    protected static final Path ENTRADA = LUGAR.resolve("projects");

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected Rodada rodada;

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
        FileSystemUtils.deleteRecursively(ENTRADA);
        Files.createDirectories(ENTRADA);
        for (String tabela : List.of("acao", "sessao", "arquivo_lido")) {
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
        return mvc.perform(get("/")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    /** O que a página mostra de cada projeto, na ordem dela: "loja-api 3 ações". */
    protected List<String> projetosNaPagina() throws Exception {
        NodeList itens = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(pagina().getBytes(StandardCharsets.UTF_8)))
                .getElementsByTagName("li");
        List<String> projetos = new ArrayList<>();
        for (int i = 0; i < itens.getLength(); i++) {
            projetos.add(((Element) itens.item(i)).getTextContent().strip().replaceAll("\\s+", " "));
        }
        return projetos;
    }
}
