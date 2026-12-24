package com.exemplo.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.util.FileSystemUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A pasta entrada/ mostra todas as funções do programa a quem segue o README, só com gente inventada. */
class ExemplosTests extends TesteDoDiario {

    private static final Path EXEMPLOS = Path.of("../entrada");
    private static final JsonMapper JSON = new JsonMapper();
    private static final Pattern CASA = Pattern.compile("/(?:home|Users)/(\\w+)");
    private static final Pattern DIA = Pattern.compile("\"timestamp\": ?\"(\\d{4}-\\d{2}-\\d{2})");

    @Test
    void osExemplosMostramProjetosDiasEOsQuatroAvisos() throws Exception {
        FileSystemUtils.copyRecursively(EXEMPLOS, ENTRADA);
        rodada.executa();

        Set<String> dias = new HashSet<>();
        for (String linha : linhas()) {
            DIA.matcher(linha).results().map(achado -> achado.group(1)).forEach(dias::add);
        }
        Set<String> projetos = new HashSet<>();
        Set<String> avisos = new HashSet<>();
        Set<String> comAcoes = new HashSet<>();
        for (String data : dias) {
            PaginaLida pagina = dia(data);
            pagina.blocos().forEach(bloco -> projetos.add(bloco.projeto()));
            pagina.avisos().forEach(aviso -> avisos.add(aviso.endereco().replaceAll(".*aviso=", "")));
            if (!pagina.texto().contains("Nenhuma ação neste dia")) {
                comAcoes.add(data);
            }
        }

        assertThat(projetos).hasSizeGreaterThanOrEqualTo(2);
        assertThat(comAcoes).hasSizeGreaterThanOrEqualTo(3);
        assertThat(avisos).containsExactlyInAnyOrder("apagou_fora", "instalou", "senhas", "testes_falhando");
        assertThat(busca("texto", "autenticacao").textos("trecho")).singleElement().asString().contains("autenticação");
        assertThat(String.join("\n", paginas())).contains("[OCULTO]");
    }

    @Test
    void osExemplosTemSubagenteAcaoRepetidaLinhaQuebradaEAcento() throws Exception {
        Map<String, Set<Path>> arquivosDaAcao = new HashMap<>();
        List<String> quebradas = new ArrayList<>();
        boolean subagente = false;
        for (Path arquivo : arquivos()) {
            for (String linha : Files.readAllLines(arquivo)) {
                try {
                    JsonNode registro = JSON.readTree(linha);
                    for (JsonNode bloco : registro.path("message").path("content")) {
                        if (bloco.path("type").asString().equals("tool_use")) {
                            arquivosDaAcao.computeIfAbsent(bloco.path("id").asString(), codigo -> new HashSet<>()).add(arquivo);
                            subagente |= registro.path("isSidechain").asBoolean() && arquivo.toString().contains("/subagents/");
                        }
                    }
                } catch (JacksonException e) {
                    quebradas.add(linha);
                }
            }
        }

        assertThat(subagente).as("ação de subagente, no arquivo dele").isTrue();
        assertThat(arquivosDaAcao.values()).as("ação em dois arquivos").anyMatch(onde -> onde.size() == 2);
        assertThat(quebradas).as("linha quebrada").isNotEmpty();
        assertThat(String.join("\n", linhas())).as("acento").containsPattern("[ãçéó]");
    }

    @Test
    void osExemplosSoTemGenteInventada() throws Exception {
        List<String> textos = new ArrayList<>(linhas());
        arquivos().forEach(arquivo -> textos.add(arquivo.toString().replaceAll("-(home|Users)-", "/$1/")));

        for (String texto : textos) {
            assertThat(CASA.matcher(texto).results().map((MatchResult achado) -> achado.group(1))).as(texto).allMatch("ana"::equals);
            assertThat(texto).doesNotContain("@");
        }
        assertThat(String.join("\n", textos)).contains("Bruno");
    }

    private static List<Path> arquivos() throws IOException {
        try (Stream<Path> tudo = Files.walk(EXEMPLOS)) {
            return tudo.filter(Files::isRegularFile).toList();
        }
    }

    private static List<String> linhas() throws IOException {
        List<String> linhas = new ArrayList<>();
        for (Path arquivo : arquivos()) {
            linhas.addAll(Files.readAllLines(arquivo));
        }
        return linhas;
    }
}
