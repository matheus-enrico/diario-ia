package com.exemplo.app.service.comando;

import com.exemplo.app.model.ArquivoDeSenhas;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Os arquivos que podem ter senhas e que um comando de ler mostrou. */
final class Leituras {

    private static final Set<String> LEITORES = Set.of("cat", "less", "head", "tail", "grep", "source", ".");
    /** As opções curtas do grep que levam um valor, colado ou na palavra seguinte. */
    private static final String COM_VALOR = "efmABCdD";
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
            if (texto.startsWith("--")) {
                temPadrao |= texto.startsWith("--regexp") || texto.startsWith("--file");
                i += LONGAS_COM_VALOR.contains(texto) ? 1 : 0;
            } else if (texto.startsWith("-") && texto.length() > 1) {
                int comValor = 1;
                while (comValor < texto.length() && COM_VALOR.indexOf(texto.charAt(comValor)) < 0) {
                    comValor++;
                }
                temPadrao |= comValor < texto.length() && "ef".indexOf(texto.charAt(comValor)) >= 0;
                i += comValor == texto.length() - 1 ? 1 : 0;
            } else {
                arquivos.add(valores.get(i));
            }
        }
        return temPadrao || arquivos.isEmpty() ? arquivos : arquivos.subList(1, arquivos.size());
    }
}
