package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Projeto;
import com.exemplo.app.model.SiteAcessado;
import com.exemplo.app.model.Tipo;
import com.exemplo.app.repository.AcaoRepository;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.repository.ResumoRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O resumo de um dia. */
@Service
public class DiarioService {

    private final AcaoRepository acoes;
    private final ProjetoRepository projetos;
    private final ResumoRepository resumo;
    private final Calendario calendario;

    public DiarioService(AcaoRepository acoes, ProjetoRepository projetos, ResumoRepository resumo, Calendario calendario) {
        this.acoes = acoes;
        this.projetos = projetos;
        this.resumo = resumo;
        this.calendario = calendario;
    }

    public LocalDate hoje() {
        return calendario.hoje();
    }

    /** Numa transação só: uma rodada que grave no meio não faz uma parte da página discordar da outra. */
    @Transactional("transacaoDeLeitura")
    public Dia dia(LocalDate data) {
        Periodo periodo = calendario.periodo(data);
        Map<Long, List<Contagem>> contagens = resumo.contagens(periodo).stream().collect(groupingBy(Contagem::projeto));
        Map<Long, List<String>> sites = resumo.sites(periodo).stream()
                .collect(groupingBy(SiteAcessado::projeto, mapping(SiteAcessado::site, toList())));
        List<Projeto> comLinhas = projetos.comAcoes(periodo).stream()
                .filter(projeto -> contagens.containsKey(projeto.id())).toList();
        Map<String, Long> repeticoes = comLinhas.stream()
                .collect(groupingBy(projeto -> NomeDoProjeto.de(projeto).nome(), counting()));
        List<Dia.Bloco> blocos = comLinhas.stream().map(projeto -> {
            NomeDoProjeto nome = NomeDoProjeto.de(projeto);
            return new Dia.Bloco(projeto.id(), repeticoes.get(nome.nome()) > 1 ? nome : nome.semCaminho(),
                    frases(contagens.get(projeto.id()), sites.getOrDefault(projeto.id(), List.of())));
        }).toList();
        return new Dia(data, blocos, blocos.isEmpty() ? semResumo(periodo) : Dia.Conteudo.RESUMO, vizinhos(periodo));
    }

    private Dia.Conteudo semResumo(Periodo periodo) {
        if (acoes.ultima().isEmpty()) {
            return Dia.Conteudo.DIARIO_VAZIO;
        }
        if (acoes.primeiraDesde(periodo.inicio()).filter(periodo.fim()::isAfter).isEmpty()) {
            return Dia.Conteudo.DIA_VAZIO;
        }
        return resumo.tipos(periodo).equals(Set.of(Tipo.LEU)) ? Dia.Conteudo.SO_LEITURAS : Dia.Conteudo.NADA_CONTOU;
    }

    private Dia.Vizinhos vizinhos(Periodo periodo) {
        return new Dia.Vizinhos(acoes.ultimaAntesDe(periodo.inicio()).map(calendario::dia).orElse(null),
                acoes.primeiraDesde(periodo.fim()).map(calendario::dia).orElse(null),
                acoes.ultima().map(calendario::dia).orElse(null));
    }

    private static List<Dia.Frase> frases(List<Contagem> contagens, List<String> sites) {
        return contagens.stream().sorted(Comparator.comparing(Contagem::linha))
                .map(contagem -> new Dia.Frase(contagem.linha(), Frases.resumo(contagem, sites))).toList();
    }
}
