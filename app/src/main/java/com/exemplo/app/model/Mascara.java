package com.exemplo.app.model;

import java.util.regex.Pattern;

/** Troca por [OCULTO] o que parece segredo, na forma nome=valor. */
public final class Mascara {

    // A barra encerra o valor porque numa pasta ela separa nomes: o que vem depois é outro nome.
    private static final Pattern NOME_IGUAL_VALOR = Pattern.compile(
            "((?:senha|password|passwd|pwd|secret|token|api_?key|access_key|private_key|credential)[\\w-]{0,64}+=)"
                    + "(?:\"[^\"]++\"?+|'[^']++'?+|[^\\s/\"'&;]++)",
            Pattern.CASE_INSENSITIVE);

    private Mascara() {
    }

    public static TextoSeguro esconde(TextoCru texto) {
        return new TextoSeguro(NOME_IGUAL_VALOR.matcher(texto.valor()).replaceAll("$1[OCULTO]"));
    }
}
