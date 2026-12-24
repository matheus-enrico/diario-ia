package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

import com.exemplo.app.model.Projeto;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Um projeto como a pessoa o reconhece: pelo nome da última pasta. O caminho é nulo quando a pasta é desconhecida. */
public record NomeDoProjeto(String nome, String caminho) {

    /** O nome de cada um, com o caminho só onde ele desfaz a dúvida entre dois de mesmo nome. */
    public static Map<Long, NomeDoProjeto> distintos(List<Projeto> projetos) {
        Map<String, Long> repeticoes = projetos.stream().collect(groupingBy(projeto -> de(projeto).nome(), counting()));
        Map<Long, NomeDoProjeto> nomes = new LinkedHashMap<>();
        for (Projeto projeto : projetos) {
            NomeDoProjeto nome = de(projeto);
            nomes.put(projeto.id(), repeticoes.get(nome.nome()) > 1 ? nome : new NomeDoProjeto(nome.nome(), null));
        }
        return nomes;
    }

    /** Como se escreve numa frase: "loja-api", ou "loja-api (/home/ana/loja-api)". */
    public String porExtenso() {
        return caminho == null ? nome : nome + " (" + caminho + ")";
    }

    public static NomeDoProjeto de(Projeto projeto) {
        String pasta = projeto.pasta();
        if (pasta.isEmpty()) {
            return new NomeDoProjeto("pasta desconhecida", null);
        }
        String ultima = pasta.substring(pasta.lastIndexOf('/') + 1);
        return new NomeDoProjeto(ultima.isEmpty() ? pasta : ultima, pasta);
    }
}
