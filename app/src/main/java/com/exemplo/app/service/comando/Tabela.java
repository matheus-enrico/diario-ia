package com.exemplo.app.service.comando;

import com.exemplo.app.model.Tipo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** A tabela de comandos da seção 4.2 do SPEC. O que não está nela é "outro comando". */
final class Tabela {

    private static final Pattern PYTHON = Pattern.compile("python[\\d.]*+");
    private static final Set<String> MAVEN = Set.of("mvn", "mvnw");
    private static final Set<String> GRADLE = Set.of("gradle", "gradlew");

    /** Em cada programa, as opções que levam um valor na palavra seguinte: ele não é o que o programa vai fazer. */
    private static final Map<String, Set<String>> COM_VALOR = Map.ofEntries(
            Map.entry("git", Set.of("-C", "-c", "--git-dir", "--work-tree", "--namespace")),
            Map.entry("mvn", Set.of("-pl", "--projects", "-f", "--file", "-P", "--activate-profiles", "-s", "--settings", "-gs",
                    "-l", "--log-file", "-T", "--threads", "-rf", "--resume-from", "-D", "--define", "-b", "--builder")),
            Map.entry("gradle", Set.of("-x", "--exclude-task", "-p", "--project-dir", "-b", "--build-file", "-c", "-g", "-I",
                    "--init-script", "--tests", "-P", "-D", "--console", "--max-workers", "--warning-mode")),
            Map.entry("npm", Set.of("--prefix", "-C", "-w", "--workspace", "--loglevel")),
            Map.entry("pnpm", Set.of("-C", "--dir", "-F", "--filter", "--loglevel")),
            Map.entry("yarn", Set.of("--cwd")), Map.entry("python", Set.of("-W", "-X")), Map.entry("go", Set.of("-C")),
            Map.entry("cargo", Set.of("--config", "-Z", "-C", "--color")), Map.entry("npx", Set.of("-p", "--package")),
            Map.entry("apt", Set.of("-o", "-t", "-c")), Map.entry("apt-get", Set.of("-o", "-t", "-c")),
            Map.entry("uv", Set.of("--directory", "--project")));

    /** Os programas e as palavras que vêm logo depois deles, sem contar as opções. Vale a primeira que casar. */
    private static final List<Regra> REGRAS = List.of(
            regra(Tipo.APAGOU, "rm rmdir unlink", ""), regra(Tipo.APAGOU, "git", "rm"), regra(Tipo.APAGOU, "git", "clean"),
            regra(Tipo.TESTOU, "npm pnpm yarn", "test"), regra(Tipo.TESTOU, "npm pnpm yarn", "run test"),
            regra(Tipo.TESTOU, "pytest", ""), regra(Tipo.TESTOU, "python", "-m pytest"),
            regra(Tipo.TESTOU, "go cargo dotnet", "test"), regra(Tipo.TESTOU, "npx", "jest"), regra(Tipo.TESTOU, "npx", "vitest"),
            regra(Tipo.COMPILOU, "npm pnpm yarn", "run build"), regra(Tipo.COMPILOU, "javac make", ""),
            regra(Tipo.COMPILOU, "go cargo dotnet", "build"),
            regra(Tipo.INSTALOU, "brew apt apt-get pip pip3 cargo go gem npm pnpm", "install"),
            regra(Tipo.INSTALOU, "npm pnpm", "i"), regra(Tipo.INSTALOU, "npm pnpm yarn uv cargo", "add"),
            regra(Tipo.INSTALOU, "python", "-m pip install"), regra(Tipo.INSTALOU, "uv", "pip install"),
            regra(Tipo.INSTALOU, "go", "get"));

    private record Regra(Tipo tipo, Set<String> programas, List<String> palavras) {
    }

    private Tabela() {
    }

    private static Regra regra(Tipo tipo, String programas, String palavras) {
        return new Regra(tipo, Set.of(programas.split(" ")), palavras.isEmpty() ? List.of() : List.of(palavras.split(" ")));
    }

    /** O tipo de um comando que começa pelo programa. Vazio se não está na tabela. */
    static Optional<Tipo> tipo(String escrito, List<Palavra> argumentos) {
        String programa = MAVEN.contains(escrito) ? "mvn" : GRADLE.contains(escrito) ? "gradle"
                : PYTHON.matcher(escrito).matches() ? "python" : escrito;
        List<String> palavras = semOpcoes(programa, argumentos);
        return switch (programa) {
            case "mvn" -> tarefa(palavras, Set.of("test", "verify"), Set.of("compile", "package", "install"));
            case "gradle" -> tarefa(palavras.stream().map(tarefa -> tarefa.substring(tarefa.lastIndexOf(':') + 1)).toList(),
                    Set.of("test", "check"), Set.of("build", "assemble"));
            case "find" -> argumentos.stream().anyMatch(palavra -> "-delete".equals(palavra.texto()))
                    ? Optional.of(Tipo.APAGOU) : Optional.empty();
            default -> REGRAS.stream().filter(regra -> regra.programas().contains(programa) && comeca(palavras, regra.palavras()))
                    .map(Regra::tipo).findFirst();
        };
    }

    private static Optional<Tipo> tarefa(List<String> tarefas, Set<String> testes, Set<String> compilacao) {
        if (tarefas.stream().anyMatch(testes::contains)) {
            return Optional.of(Tipo.TESTOU);
        }
        return tarefas.stream().anyMatch(compilacao::contains) ? Optional.of(Tipo.COMPILOU) : Optional.empty();
    }

    private static boolean comeca(List<String> palavras, List<String> esperadas) {
        return palavras.size() >= esperadas.size() && palavras.subList(0, esperadas.size()).equals(esperadas);
    }

    /** Palavra entre aspas fica vazia no lugar dela: não casa com nada. O "-m" do Python e o "+nightly" do cargo são à parte. */
    private static List<String> semOpcoes(String programa, List<Palavra> argumentos) {
        Set<String> comValor = COM_VALOR.getOrDefault(programa, Set.of());
        List<String> palavras = new ArrayList<>();
        for (int i = 0; i < argumentos.size(); i++) {
            Palavra palavra = argumentos.get(i);
            if ("python".equals(programa) && "-m".equals(palavra.texto())) {
                palavras.add("-m");
            } else if (palavra.opcao()) {
                i += comValor.contains(palavra.texto()) ? 1 : 0;
            } else if (!palavra.texto().startsWith("+")) {
                palavras.add(palavra.entreAspas() ? "" : palavra.texto());
            }
        }
        return palavras;
    }
}
