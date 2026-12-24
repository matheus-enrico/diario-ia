package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Dependencias;
import com.exemplo.app.model.Mudanca;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.Tipo;
import com.exemplo.app.model.Uso;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/** As ações de uma linha da IA, com o tipo de cada uma pela ferramenta que ela usou. */
final class TradutorDeUsos {

    /** O nome do servidor, sem a pessoa que vem antes dele nem a porta que vem depois. */
    private static final Pattern SERVIDOR = Pattern.compile(
            "https?://(?:[^/?#\\\\]*@)?(\\[[0-9a-f:.]+]|[^/?#\\\\@:\\s]+)(?::\\d*)?(?:[/?#\\\\].*)?",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private TradutorDeUsos() {
    }

    static List<Uso> usos(JsonNode blocos, Optional<TextoCru> pasta) throws LinhaInvalida {
        List<Uso> usos = new ArrayList<>();
        for (JsonNode bloco : blocos) {
            if ("tool_use".equals(bloco.path("type").asString(""))) {
                usos.add(uso(bloco, pasta));
            }
        }
        return usos;
    }

    private static Uso uso(JsonNode bloco, Optional<TextoCru> pasta) throws LinhaInvalida {
        String ferramenta = texto(bloco, "name").orElseThrow(LinhaInvalida::new);
        JsonNode entrada = bloco.path("input");
        Tipo tipo = tipo(ferramenta);
        boolean comando = "Bash".equals(ferramenta);
        Optional<String> detalhe = switch (tipo) {
            case OUTRO -> comando ? texto(entrada, "command") : Optional.empty();
            case ACESSOU_SITE -> texto(entrada, "url").flatMap(TradutorDeUsos::site);
            default -> texto(entrada, "NotebookEdit".equals(ferramenta) ? "notebook_path" : "file_path")
                    .map(caminho -> normaliza(caminho, pasta));
        };
        // Sem o arquivo ou o site, não dá para dizer o que a ação fez: sobra o nome da ferramenta.
        return new Uso(Campos.identificador(bloco.path("id")), detalhe.isPresent() ? tipo : Tipo.OUTRO,
                new TextoCru(detalhe.orElse(ferramenta)), comando && detalhe.isPresent(), pasta,
                detalhe.filter(Dependencias::moramEm).flatMap(caminho -> mudanca(tipo, entrada)));
    }

    private static Optional<Mudanca> mudanca(Tipo tipo, JsonNode entrada) {
        return switch (tipo) {
            case ESCREVEU -> Optional.of(new Mudanca(new TextoCru(""), new TextoCru(entrada.path("content").asString(""))));
            case ALTEROU -> {
                List<JsonNode> edicoes = entrada.path("edits").isArray() ? entrada.path("edits").valueStream().toList() : List.of(entrada);
                yield Optional.of(new Mudanca(junta(edicoes, "old_string"), junta(edicoes, "new_string")));
            }
            default -> Optional.empty();
        };
    }

    private static TextoCru junta(List<JsonNode> edicoes, String campo) {
        return new TextoCru(edicoes.stream().map(edicao -> edicao.path(campo).asString("")).collect(Collectors.joining("\n")));
    }

    private static Tipo tipo(String ferramenta) {
        return switch (ferramenta) {
            case "Write" -> Tipo.ESCREVEU;
            case "Edit", "MultiEdit", "NotebookEdit" -> Tipo.ALTEROU;
            case "Read" -> Tipo.LEU;
            case "WebFetch" -> Tipo.ACESSOU_SITE;
            default -> Tipo.OUTRO;
        };
    }

    private static Optional<String> texto(JsonNode entrada, String campo) {
        JsonNode valor = entrada.path(campo);
        return valor.isString() && !valor.stringValue().isBlank() ? Optional.of(valor.stringValue()) : Optional.empty();
    }

    /** O mesmo arquivo escrito de outro jeito, como "a/../b" ou a partir da pasta, conta uma vez só. */
    private static String normaliza(String caminho, Optional<TextoCru> pasta) {
        try {
            return Path.of(pasta.map(TextoCru::valor).orElse("")).resolve(caminho).normalize().toString();
        } catch (InvalidPathException e) {
            return caminho;
        }
    }

    private static Optional<String> site(String endereco) {
        Matcher servidor = SERVIDOR.matcher(endereco.strip());
        return servidor.matches() ? Optional.of(servidor.group(1)) : Optional.empty();
    }
}
