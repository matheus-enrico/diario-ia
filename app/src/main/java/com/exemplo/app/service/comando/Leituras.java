package com.exemplo.app.service.comando;

import com.exemplo.app.model.ArquivoDeSenhas;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Os arquivos que podem ter senhas e que um comando de ler mostrou. */
final class Leituras {

    private static final Set<String> LEITORES = Set.of("cat", "less", "head", "tail", "grep", "source", ".");
    /** As opções curtas do grep que levam um valor, colado ou na palavra seguinte. */
    private static final String COM_VALOR = "efmABCdD";
    private static final Pattern PADRAO = Pattern.compile("-[ef]|--(?:regexp|file)(?:=|\\z)");
    private static final Set<String> LONGAS_COM_VALOR = Set.of("--regexp", "--file", "--max-count", "--context", "--after-context",
            "--before-context", "--include", "--exclude", "--exclude-dir", "--exclude-from", "--label");

    private Leituras() {
    }

    static List<Letras> deSenhas(String programa, List<Palavra> argumentos, Pastas pastas) {
        if (!LEITORES.contains(programa)) {
            return List.of();
        }
        List<Expansao.Valor> valores = argumentos.stream().map(palavra -> Expansao.de(palavra, pastas)).toList();
        List<Expansao.Valor> arquivos = switch (programa) {
            case "grep" -> doGrep(valores);
            // O resto são argumentos do que está no arquivo.
            case "source", "." -> valores.stream().limit(1).toList();
            default -> valores.stream().filter(valor -> !valor.texto().startsWith("-")).toList();
        };
        return arquivos.stream().filter(valor -> valor.nomeCerto() && ArquivoDeSenhas.parece(valor.texto()))
                // Numa pasta que não dá para saber, o nome ainda diz que é de senhas.
                .map(valor -> valor.certo() ? valor.letras().caminho(pastas.atual()).orElse(valor.letras()) : valor.letras()).toList();
    }

    /** Sem -e nem -f, a primeira palavra é o que se procura, e não um arquivo. */
    private static List<Expansao.Valor> doGrep(List<Expansao.Valor> valores) {
        List<Expansao.Valor> arquivos = new ArrayList<>();
        boolean temPadrao = false;
        for (int i = 0; i < valores.size(); i++) {
            String texto = valores.get(i).texto();
            if (texto.startsWith("-") && texto.length() > 1) {
                String opcao = texto.startsWith("--") ? texto : curtaComValor(texto);
                temPadrao |= PADRAO.matcher(opcao).lookingAt();
                i += valorNaSeguinte(opcao) ? 1 : 0;
            } else {
                arquivos.add(valores.get(i));
            }
        }
        return arquivos.stream().skip(temPadrao ? 0 : 1).toList();
    }

    /** O valor de uma opção curta pode vir colado nela. */
    private static boolean valorNaSeguinte(String opcao) {
        return LONGAS_COM_VALOR.contains(opcao) || opcao.length() == 2 && !"--".equals(opcao);
    }

    /** Em "-rne", só o "-e" leva valor, e o que vier depois dele. Vazia se nenhuma leva. */
    private static String curtaComValor(String juntas) {
        for (int i = 1; i < juntas.length(); i++) {
            if (COM_VALOR.indexOf(juntas.charAt(i)) >= 0) {
                return "-" + juntas.substring(i);
            }
        }
        return "";
    }
}
