package com.exemplo.app.service.comando;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Os caminhos completos que um comando de apagar aponta. O que não dá para saber fica de fora. */
final class Apagados {

    /** Só mostram o que apagariam, ou não mexem no arquivo. */
    private static final Pattern SO_MOSTRA = Pattern.compile("-[a-zA-Z]*n[a-zA-Z]*|--dry-run|--cached");
    /** O repositório não é o da pasta atual. */
    private static final Pattern OUTRO_LUGAR = Pattern.compile("--git-dir|--work-tree");
    private static final Set<String> OPCOES_DO_FIND = Set.of("-H", "-L", "-P");
    private static final Set<String> COMECO_DO_FILTRO = Set.of("(", "!", ",");

    private Apagados() {
    }

    static List<Letras> caminhos(String programa, List<Palavra> argumentos, Pastas pastas) {
        List<Expansao.Valor> valores = argumentos.stream().map(palavra -> Expansao.de(palavra, pastas)).toList();
        return switch (programa) {
            case "git" -> doGit(valores, pastas.atual());
            case "find" -> {
                List<Expansao.Valor> achados = doFind(valores);
                yield achados.isEmpty() ? daPasta(pastas.atual()) : completos(achados, pastas.atual());
            }
            default -> completos(Expansao.semOpcoes(valores, Set.of()), pastas.atual());
        };
    }

    private static List<Letras> completos(List<Expansao.Valor> valores, Letras pasta) {
        return valores.stream().filter(Expansao.Valor::certo).map(valor -> valor.letras().caminho(pasta))
                .flatMap(Optional::stream).toList();
    }

    private static List<Letras> daPasta(Letras pasta) {
        return pasta == null ? List.of() : List.of(pasta);
    }

    /** Os caminhos vêm antes do primeiro filtro. Sem nenhum, é a pasta atual. */
    private static List<Expansao.Valor> doFind(List<Expansao.Valor> valores) {
        return valores.stream().dropWhile(valor -> OPCOES_DO_FIND.contains(valor.texto()))
                .takeWhile(valor -> !valor.texto().startsWith("-") && !COMECO_DO_FILTRO.contains(valor.texto())).toList();
    }

    private static List<Letras> doGit(List<Expansao.Valor> valores, Letras atual) {
        int verbo = 0;
        Letras pasta = atual;
        while (verbo < valores.size() && valores.get(verbo).texto().startsWith("-")) {
            String opcao = valores.get(verbo).texto();
            if (OUTRO_LUGAR.matcher(opcao).lookingAt()) {
                return List.of();
            }
            if ("-C".equals(opcao) && verbo + 1 < valores.size()) {
                pasta = completos(List.of(valores.get(verbo + 1)), pasta).stream().findFirst().orElse(null);
            }
            verbo += "-c".equalsIgnoreCase(opcao) ? 2 : 1;
        }
        return verbo >= valores.size() ? List.of()
                : doVerbo("clean".equals(valores.get(verbo).texto()), valores.subList(verbo + 1, valores.size()), pasta);
    }

    /** O que vem depois de "git clean" ou de "git rm". Sem caminho, o "clean" limpa a pasta atual. */
    private static List<Letras> doVerbo(boolean limpa, List<Expansao.Valor> resto, Letras pasta) {
        if (resto.stream().takeWhile(valor -> !"--".equals(valor.texto())).anyMatch(valor -> SO_MOSTRA.matcher(valor.texto()).matches())) {
            return List.of();
        }
        List<Expansao.Valor> caminhos = Expansao.semOpcoes(resto, limpa ? Set.of("-e", "--exclude") : Set.of());
        // ":/x" e ":(top)x" partem da raiz do repositório, que não dá para saber qual é.
        return limpa && caminhos.isEmpty() ? daPasta(pasta)
                : completos(caminhos.stream().filter(valor -> !valor.texto().startsWith(":")).toList(), pasta);
    }
}
