package com.exemplo.app.service.diario;

import com.exemplo.app.model.Projeto;

/** Um projeto como a pessoa o reconhece: pelo nome da última pasta. O caminho é nulo quando a pasta é desconhecida. */
public record NomeDoProjeto(String nome, String caminho) {

    static NomeDoProjeto de(Projeto projeto) {
        String pasta = projeto.pasta();
        if (pasta.isEmpty()) {
            return new NomeDoProjeto("pasta desconhecida", null);
        }
        String ultima = pasta.substring(pasta.lastIndexOf('/') + 1);
        return new NomeDoProjeto(ultima.isEmpty() ? pasta : ultima, pasta);
    }

    NomeDoProjeto semCaminho() {
        return new NomeDoProjeto(nome, null);
    }
}
