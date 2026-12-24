package com.exemplo.app.service.comando;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Os nomes dos pacotes que um comando de instalar traz, sem a versão. Sem nome, instala só o que o projeto já pedia. */
final class Pacotes {

    private static final Set<String> VERBOS = Set.of("install", "i", "add", "get");
    /** Também tira o que vem entre colchetes, como em {@code uvicorn[standard]}. */
    private static final Pattern NOME = Pattern.compile("@?+[^@=<>!~\\[;,\\s]++");
    /** O que já está no computador não é um pacote com nome. */
    private static final Pattern DAQUI = Pattern.compile("[./~-].*+|(?:file|link|workspace):.*+", Pattern.DOTALL);
    private static final Pattern ENDERECO = Pattern.compile("(?:[a-z]++\\+)?+[a-z]++://\\S++");

    private static final Set<String> DO_NPM = Set.of("--prefix", "-C", "--dir", "-w", "--workspace", "--registry", "--loglevel", "--tag",
            "--omit", "--include", "--cache", "--cwd");
    private static final Set<String> DO_PIP = Set.of("-r", "--requirement", "--requirements", "-c", "--constraint", "-e", "--editable",
            "-i", "--index-url", "--extra-index-url", "-t", "--target", "--prefix", "--root", "-f", "--find-links", "--python",
            "--platform", "--no-binary", "--only-binary", "--proxy", "--timeout", "--retries", "--cache-dir", "--trusted-host", "--log");
    /** Em cada programa, as opções que levam um valor na palavra seguinte. */
    private static final Map<String, Set<String>> COM_VALOR = Map.of(
            "npm", DO_NPM, "yarn", DO_NPM,
            "pnpm", Set.of("-C", "--dir", "-F", "--filter", "--registry", "--loglevel"),
            "pip", DO_PIP, "pip3", DO_PIP,
            "uv", Set.of("--directory", "--project", "--index-url", "--extra-index-url", "--index", "--default-index", "--python", "-p",
                    "--group", "--optional", "--extra", "-r", "--requirements", "-c", "--constraints", "--tag", "--branch", "--rev",
                    "--target", "--prefix", "--package"),
            "cargo", Set.of("-F", "--features", "--rename", "-p", "--package", "--path", "--git", "--branch", "--tag", "--rev",
                    "--manifest-path", "--registry", "--version", "--vers", "--root", "-j", "--jobs", "--bin", "--example",
                    "--profile", "--target", "--index", "--config", "-Z", "-C", "--color"),
            "gem", Set.of("-v", "--version", "-i", "--install-dir", "-n", "--bindir", "-s", "--source", "-P", "--platform"),
            "go", Set.of("-C", "-tags", "-ldflags", "-o", "-p", "-mod", "-modfile"));
    private static final Set<String> DO_APT = Set.of("-o", "-t", "-c", "--target-release", "--option", "--config-file");

    private Pacotes() {
    }

    static List<Letras> nomes(String programa, List<Palavra> argumentos, Pastas pastas) {
        Set<String> comValor = programa.startsWith("python") ? DO_PIP : programa.startsWith("apt") ? DO_APT
                : COM_VALOR.getOrDefault(programa, Set.of());
        List<Expansao.Valor> valores = argumentos.stream().map(palavra -> Expansao.de(palavra, pastas)).toList();
        int verbo = 0;
        while (verbo < valores.size() && !VERBOS.contains(valores.get(verbo).texto())) {
            verbo += comValor.contains(valores.get(verbo).texto()) ? 2 : 1;
        }
        return Expansao.semOpcoes(valores.subList(Math.min(verbo + 1, valores.size()), valores.size()), comValor).stream()
                .filter(Expansao.Valor::certo).map(valor -> nome(valor.letras())).filter(Objects::nonNull).toList();
    }

    /** Nulo se não é o nome de um pacote. */
    private static Letras nome(Letras escrito) {
        String texto = escrito.texto();
        if (DAQUI.matcher(texto).matches()) {
            return null;
        }
        if (ENDERECO.matcher(texto).matches()) {
            return escrito;
        }
        Matcher nome = NOME.matcher(texto);
        return nome.lookingAt() ? escrito.pedaco(0, nome.end()) : null;
    }
}
