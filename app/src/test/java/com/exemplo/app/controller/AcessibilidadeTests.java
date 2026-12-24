package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.mensagem;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.Resposta;
import com.exemplo.app.TesteDoDiario;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** O que um leitor de tela precisa achar em toda página, inclusive nas de erro. */
class AcessibilidadeTests extends TesteDoDiario {

    private static final String DAQUI = "Host: localhost";
    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";
    private static final double CONTRASTE_MINIMO = 4.5;
    private static final Pattern COR = Pattern.compile("(?m)^\\s*(color|background):\\s*([^;]+);");
    private static final Pattern REGRA = Pattern.compile("([^{}]+)\\{([^{}]*)}");
    private static final Pattern HEXADECIMAL = Pattern.compile("#(?:[0-9a-f]{3}|[0-9a-f]{6})");

    @Test
    void todaPaginaTemIdiomaTituloRegiaoPrincipalERotulos() throws Exception {
        for (Map.Entry<String, Resposta> pagina : todasAsPaginas().entrySet()) {
            String qual = pagina.getKey();
            Element raiz = raiz(pagina.getValue());

            assertThat(raiz.getAttribute("lang")).as(qual).isEqualTo("pt-BR");
            assertThat(textos(raiz, "title")).as(qual).singleElement().asString().contains("Diário de IA");
            assertThat(textos(raiz, "main")).as(qual).hasSize(1);
            assertThat(textos(raiz, "h1")).as(qual).singleElement().asString().isNotBlank();
            confereTitulosEmOrdem(qual, raiz);
            confereCampos(qual, raiz);
            assertThat(Stream.of("a", "button").flatMap(nome -> textos(raiz, nome).stream())).as(qual)
                    .allSatisfy(texto -> assertThat(texto).isNotBlank());
        }
    }

    @Test
    void cadaTipoDePaginaTemTituloProprio() throws Exception {
        Map<String, Resposta> paginas = todasAsPaginas();

        assertThat(Stream.of("/", "detalhes", "/busca", "conversa", "/nao-existe", "/?dia=ontem", "403", "405", "500")
                .map(qual -> textos(raiz(paginas.get(qual)), "title").getFirst())).doesNotHaveDuplicates();
    }

    @Test
    void erroDeCampoELigadoAoCampo() throws Exception {
        for (Map.Entry<String, String> caso : Map.of("texto=", "texto", "texto=" + "a".repeat(201), "texto", "texto=a&de=ontem", "de",
                "texto=a&ate=2026-02-30", "ate", "texto=a&de=2026-12-23&ate=2026-12-22", "ate").entrySet()) {
            Element raiz = raiz(pede("GET", "/busca?" + caso.getKey(), DAQUI));

            List<Element> errados = elementos(raiz, "input").stream().filter(campo -> campo.hasAttribute("aria-invalid")).toList();
            assertThat(errados).as(caso.getKey()).extracting(campo -> campo.getAttribute("id")).containsExactly(caso.getValue());
            String explicacao = errados.getFirst().getAttribute("aria-describedby");
            assertThat(elementos(raiz, "p").stream().filter(texto -> texto.getAttribute("id").equals(explicacao))).as(caso.getKey())
                    .singleElement().satisfies(texto -> assertThat(texto.getTextContent()).isNotBlank());
        }
    }

    /**
     * Quem define texto e fundo juntos, como um botão, é conferido como par. Os outros textos são conferidos sobre todos os
     * outros fundos: mais do que as páginas usam, para uma combinação nova não escapar.
     */
    @Test
    void todoTextoTemContrasteSuficiente() throws Exception {
        String estilo = pede("GET", "/estilo.css", DAQUI).corpo();
        Set<String> textos = new TreeSet<>();
        Set<String> fundos = new TreeSet<>();
        for (MatchResult regra : REGRA.matcher(estilo).results().toList()) {
            Map<String, String> cores = new HashMap<>();
            COR.matcher(regra.group(2)).results().forEach(cor -> cores.put(cor.group(1), cor.group(2)));
            assertThat(cores.values()).as("cor que o teste sabe ler").allMatch(cor -> HEXADECIMAL.matcher(cor).matches());
            if (cores.size() == 2) {
                confereContraste(cores.get("color"), cores.get("background"));
            }
            // O fundo da página inteira vale para todos os textos.
            if (cores.size() == 1 || regra.group(1).strip().equals("body")) {
                Optional.ofNullable(cores.get("color")).ifPresent(textos::add);
                Optional.ofNullable(cores.get("background")).ifPresent(fundos::add);
            }
        }

        assertThat(textos).hasSizeGreaterThan(3);
        assertThat(fundos).contains("#1c1c1e", "#232325", "#2c2c2e");
        assertThat(estilo).as("transparência muda o contraste").doesNotContain("opacity");
        textos.forEach(texto -> fundos.forEach(fundo -> confereContraste(texto, fundo)));
    }

    private static void confereContraste(String texto, String fundo) {
        assertThat(contraste(texto, fundo)).as("%s sobre %s", texto, fundo).isGreaterThanOrEqualTo(CONTRASTE_MINIMO);
    }

    /** Uma de cada rota, com e sem conteúdo, e uma de cada erro. */
    private Map<String, Resposta> todasAsPaginas() throws Exception {
        escreve("s1.jsonl", acoes("s1", LOJA, DIA + "T14:30:00.000Z", IntStream.range(0, 101).mapToObj(n -> "t" + n).toArray(String[]::new)),
                uso("s1", LOJA, DIA + "T14:31:00.000Z", "criou", "Write", "file_path", LOJA + "/a.txt"),
                uso("s1", LOJA, DIA + "T14:32:00.000Z", "leu", "Read", "file_path", LOJA + "/.env"),
                uso("s1", LOJA, DIA + "T14:33:00.000Z", "recusada", "Bash", "command", "mvn test"),
                recusada("s1", DIA + "T14:34:00.000Z", "recusada"),
                mensagem("user", "s1", LOJA, DIA + "T14:35:00.000Z", "m1", "o login falha"));
        rodada.executa();

        Map<String, Resposta> paginas = new LinkedHashMap<>();
        for (String caminho : List.of("/", "/?dia=2020-01-01", "/busca", "/busca?texto=login", "/busca?texto=inexistente", "/busca?texto=",
                "/busca?texto=a&de=ontem", "/nao-existe", "/?dia=ontem", "/detalhes?dia=" + DIA + "&projeto=999999&linha=outros")) {
            paginas.put(caminho, pede("GET", caminho, DAQUI));
        }
        List<String> detalhes = dia(DIA).links().stream().map(PaginaLida.Link::endereco).filter(endereco -> endereco.startsWith("/detalhes")).toList();
        assertThat(detalhes).hasSize(3).anyMatch(endereco -> endereco.contains("aviso=")).anyMatch(endereco -> endereco.contains("linha=fora"));
        for (String endereco : detalhes) {
            paginas.put(endereco, pede("GET", endereco, DAQUI));
        }
        String outros = detalhes.stream().filter(endereco -> endereco.contains("linha=outros")).findFirst().orElseThrow();
        paginas.put("detalhes", pede("GET", outros + "&pagina=2", DAQUI));
        // Linhas que só têm o que não conta, e uma vazia: não há frase para servir de título.
        for (String linha : List.of("testes", "arquivos", "sites")) {
            paginas.put("detalhes de " + linha, pede("GET", outros.replace("outros", linha), DAQUI));
        }
        paginas.put("conversa", pede("GET", "/conversa?sessao=s1&mensagem=m1", DAQUI));
        assertThat(paginas.values()).extracting(Resposta::codigo).containsOnly(200, 400, 404);
        paginas.put("conversa que não existe", pede("GET", "/conversa?sessao=s1&mensagem=x", DAQUI));
        paginas.put("403", pede("GET", "/", "Host: mau.exemplo"));
        paginas.put("405", pede("POST", "/", DAQUI));
        paginas.put("500", pede("GET", "/teste/quebrada", DAQUI));
        return paginas;
    }

    private static void confereTitulosEmOrdem(String qual, Element raiz) {
        List<Integer> niveis = elementos(raiz, "*").stream().map(Element::getTagName).filter(nome -> nome.matches("h[1-6]"))
                .map(nome -> nome.charAt(1) - '0').toList();
        assertThat(niveis.getFirst()).as(qual).isEqualTo(1);
        for (int i = 1; i < niveis.size(); i++) {
            assertThat(niveis.get(i)).as("%s: nenhum nível é pulado em %s", qual, niveis).isLessThanOrEqualTo(niveis.get(i - 1) + 1);
        }
    }

    private static void confereCampos(String qual, Element raiz) {
        List<String> rotulados = elementos(raiz, "label").stream().filter(rotulo -> !rotulo.getTextContent().isBlank())
                .map(rotulo -> rotulo.getAttribute("for")).toList();
        assertThat(Stream.of("input", "select", "textarea").flatMap(nome -> elementos(raiz, nome).stream())
                .map(campo -> campo.getAttribute("id"))).as(qual).allMatch(rotulados::contains).doesNotHaveDuplicates();
    }

    /** A conta da WCAG: de 1, sem diferença, a 21, preto no branco. */
    private static double contraste(String uma, String outra) {
        double a = luminosidade(uma);
        double b = luminosidade(outra);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminosidade(String cor) {
        String seis = cor.length() == 4 ? cor.replaceAll("([0-9a-f])", "$1$1") : cor;
        double[] peso = {0.2126, 0.7152, 0.0722};
        return IntStream.range(0, 3).mapToDouble(i -> {
            double parte = Integer.parseInt(seis.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            return peso[i] * (parte <= 0.04045 ? parte / 12.92 : Math.pow((parte + 0.055) / 1.055, 2.4));
        }).sum();
    }

    private static Element raiz(Resposta resposta) {
        try {
            return PaginaLida.de(resposta.corpo()).documento().getDocumentElement();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static List<String> textos(Element raiz, String nome) {
        return elementos(raiz, nome).stream().map(elemento -> elemento.getTextContent().strip()).toList();
    }

    private static List<Element> elementos(Element raiz, String nome) {
        NodeList achados = raiz.getElementsByTagName(nome);
        return IntStream.range(0, achados.getLength()).mapToObj(i -> (Element) achados.item(i)).toList();
    }
}
