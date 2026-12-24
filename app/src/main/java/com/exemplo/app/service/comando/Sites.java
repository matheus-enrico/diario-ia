package com.exemplo.app.service.comando;

import com.exemplo.app.model.Faixa;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Os sites que um curl ou wget acessou, fora do próprio computador. */
final class Sites {

    /** O que não casa por inteiro, como um nome vindo de uma variável, não é adivinhado. */
    private static final Pattern ENDERECO = Pattern.compile("(?:--url=)?[\"']?https?://(?:[^/?#]*@)?+"
            + "(\\[[0-9a-f:.]++]|[\\p{L}\\p{N}._-]++)(?::\\d*+)?+[\"']?(?:[/?#].*+)?", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** As opções seguidas de um valor que pode ser um endereço, mas não é o que se acessa. */
    private static final Map<String, Set<String>> COM_VALOR = Map.of(
            "curl", Set.of("-H", "--header", "-d", "--data", "--data-raw", "--data-binary", "--data-urlencode", "--data-ascii",
                    "--json", "-F", "--form", "--form-string", "-e", "--referer", "-x", "--proxy", "--preproxy", "-A",
                    "--user-agent", "-b", "--cookie", "-w", "--write-out", "-o", "--output", "-u", "--user"),
            "wget", Set.of("--header", "--referer", "--post-data", "--body-data", "-U", "--user-agent", "-B", "--base", "-O"));

    private Sites() {
    }

    static List<Faixa> acessados(String programa, List<Palavra> argumentos) {
        List<Faixa> sites = new ArrayList<>();
        Set<String> comValor = COM_VALOR.get(programa);
        for (int i = 0; comValor != null && i < argumentos.size(); i++) {
            Palavra palavra = argumentos.get(i);
            if (comValor.contains(palavra.texto())) {
                i++;
            } else {
                servidor(palavra).ifPresent(sites::add);
            }
        }
        return sites;
    }

    private static Optional<Faixa> servidor(Palavra palavra) {
        Matcher endereco = ENDERECO.matcher(palavra.texto());
        return endereco.matches() && !daqui(endereco.group(1).toLowerCase(Locale.ROOT))
                ? Optional.of(new Faixa(palavra.inicio() + endereco.start(1), palavra.inicio() + endereco.end(1)))
                : Optional.empty();
    }

    /** Se o servidor é o próprio computador, escrito por nome ou por número. */
    private static boolean daqui(String servidor) {
        String nome = servidor.endsWith(".") ? servidor.substring(0, servidor.length() - 1) : servidor;
        if ("localhost".equals(nome) || nome.endsWith(".localhost")) {
            return true;
        }
        try {
            InetAddress numero = InetAddress.ofLiteral(nome.replaceAll("[\\[\\]]", ""));
            return numero.isLoopbackAddress() || numero.isAnyLocalAddress();
        } catch (IllegalArgumentException e) {
            // Não é um número: é o nome de outro servidor.
            return false;
        }
    }
}
