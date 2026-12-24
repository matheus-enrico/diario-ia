package com.exemplo.app.model;

import java.util.Locale;
import java.util.Set;

/** Os nomes de arquivo que costumam guardar senhas, da seção 4.4 do SPEC. */
public final class ArquivoDeSenhas {

    private static final Set<String> NOMES = Set.of(".env", "credentials", "credentials.json", ".netrc", "id_rsa", "id_ed25519");
    private static final Set<String> MODELOS = Set.of(".env.example", ".env.sample", ".env.template");

    private ArquivoDeSenhas() {
    }

    /** Pelo nome depois da última barra. O Mac não distingue maiúsculas, então aqui também não. */
    public static boolean parece(String caminho) {
        String nome = caminho.substring(caminho.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        if (MODELOS.contains(nome) || nome.endsWith(".pub")) {
            return false;
        }
        return NOMES.contains(nome) || nome.startsWith(".env.") || nome.endsWith(".pem") || nome.endsWith(".key")
                || nome.endsWith(".p12");
    }
}
