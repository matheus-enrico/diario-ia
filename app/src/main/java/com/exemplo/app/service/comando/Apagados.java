package com.exemplo.app.service.comando;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Os caminhos completos que um comando de apagar aponta. O que não dá para saber fica de fora. */
final class Apagados {

    /** Só mostram o que apagariam, ou não mexem no arquivo. */
    private static final Pattern SO_MOSTRA = Pattern.compile("-[a-zA-Z]*n[a-zA-Z]*|--dry-run|--cached");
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
            default -> completos(semOpcoes(valores, Set.of()), pastas.atual());
        };
    }

    private static List<Letras> completos(List<Expansao.Valor> valores, Letras pasta) {
        return valores.stream().filter(Expansao.Valor::certo).map(valor -> valor.letras().caminho(pasta))
                .flatMap(Optional::stream).toList();
    }

    private static List<Letras> daPasta(Letras pasta) {
        return pasta == null ? List.of() : List.of(pasta);
    }

    /** Depois de "--", tudo é caminho. */
    private static List<Expansao.Valor> semOpcoes(List<Expansao.Valor> valores, Set<String> comValor) {
        List<Expansao.Valor> caminhos = new ArrayList<>();
        boolean soCaminhos = false;
        for (int i = 0; i < valores.size(); i++) {
            String texto = valores.get(i).texto();
            if (soCaminhos || !texto.startsWith("-")) {
                caminhos.add(valores.get(i));
            } else {
                soCaminhos = "--".equals(texto);
                i += comValor.contains(texto) ? 1 : 0;
            }
        }
        return caminhos;
    }

    /** Os caminhos vêm antes do primeiro filtro. Sem nenhum, é a pasta atual. */
    private static List<Expansao.Valor> doFind(List<Expansao.Valor> valores) {
        return valores.stream().dropWhile(valor -> OPCOES_DO_FIND.contains(valor.texto()))
                .takeWhile(valor -> !valor.texto().startsWith("-") && !COMECO_DO_FILTRO.contains(valor.texto())).toList();
    }

    private static List<Letras> doGit(List<Expansao.Valor> valores, Letras atual) {
        Letras pasta = atual;
        int verbo = 0;
        while (verbo < valores.size() && valores.get(verbo).texto().startsWith("-")) {
            String opcao = valores.get(verbo).texto();
            boolean comValor = "-C".equals(opcao) || "-c".equals(opcao);
            if ("-C".equals(opcao) && verbo + 1 < valores.size()) {
                Expansao.Valor nova = valores.get(verbo + 1);
                pasta = nova.certo() ? nova.letras().caminho(pasta).orElse(null) : null;
            } else if (!comValor && (opcao.startsWith("--git-dir") || opcao.startsWith("--work-tree"))) {
                return List.of();
            }
            verbo += comValor ? 2 : 1;
        }
        if (verbo >= valores.size()) {
            return List.of();
        }
        boolean limpa = "clean".equals(valores.get(verbo).texto());
        List<Expansao.Valor> resto = valores.subList(verbo + 1, valores.size());
        if (resto.stream().takeWhile(valor -> !"--".equals(valor.texto())).anyMatch(valor -> SO_MOSTRA.matcher(valor.texto()).matches())) {
            return List.of();
        }
        List<Expansao.Valor> caminhos = semOpcoes(resto, limpa ? Set.of("-e", "--exclude") : Set.of()).stream()
                // ":/x" e ":(top)x" partem da raiz do repositório, que não dá para saber qual é.
                .filter(valor -> !valor.texto().startsWith(":")).toList();
        return limpa && caminhos.isEmpty() ? daPasta(pasta) : completos(caminhos, pasta);
    }
}
