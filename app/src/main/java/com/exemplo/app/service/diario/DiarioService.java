package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

import com.exemplo.app.model.TotalDoProjeto;
import com.exemplo.app.repository.ProjetoRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class DiarioService {

    private static final String PASTA_DESCONHECIDA = "pasta desconhecida";

    private final ProjetoRepository projetos;

    public DiarioService(ProjetoRepository projetos) {
        this.projetos = projetos;
    }

    public List<ProjetoDoDiario> projetos() {
        List<TotalDoProjeto> totais = projetos.totais();
        Map<String, Long> repeticoes = totais.stream().collect(groupingBy(total -> nome(total.pasta()), counting()));
        return totais.stream().map(total -> {
            String nome = nome(total.pasta());
            boolean mostraCaminho = repeticoes.get(nome) > 1 && !total.pasta().isEmpty();
            return new ProjetoDoDiario(nome, mostraCaminho ? total.pasta() : null, quantidade(total.acoes()));
        }).toList();
    }

    private static String nome(String pasta) {
        if (pasta.isEmpty()) {
            return PASTA_DESCONHECIDA;
        }
        String ultima = pasta.substring(pasta.lastIndexOf('/') + 1);
        return ultima.isEmpty() ? pasta : ultima;
    }

    private static String quantidade(long acoes) {
        return acoes == 1 ? "1 ação" : acoes + " ações";
    }
}
