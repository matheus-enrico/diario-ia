package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toSet;

import com.exemplo.app.model.AvisoContado;
import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Projeto;
import com.exemplo.app.model.SiteAcessado;
import com.exemplo.app.model.Tipo;
import com.exemplo.app.repository.AcaoRepository;
import com.exemplo.app.repository.AvisoRepository;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.repository.ResumoRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O resumo de um dia. */
@Service
public class DiarioService {

    private static final int MAIS_LINHAS = 5;

    private final AcaoRepository acoes;
    private final ProjetoRepository projetos;
    private final ResumoRepository resumo;
    private final AvisoRepository avisos;
    private final Calendario calendario;

    public DiarioService(AcaoRepository acoes, ProjetoRepository projetos, ResumoRepository resumo, AvisoRepository avisos,
            Calendario calendario) {
        this.acoes = acoes;
        this.projetos = projetos;
        this.resumo = resumo;
        this.avisos = avisos;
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
        Set<Long> comFora = resumo.comForaDaContagem(periodo);
        List<AvisoContado> contados = avisos.avisos(periodo);
        Set<Long> comAviso = contados.stream().map(AvisoContado::projeto).collect(toSet());
        List<Projeto> comAcoes = projetos.comAcoes(periodo);
        List<Projeto> comBloco = comAcoes.stream()
                .filter(projeto -> contagens.containsKey(projeto.id()) || comFora.contains(projeto.id())).toList();
        // Um projeto em que a IA só leu arquivos não tem bloco, mas pode ter aviso.
        Map<Long, NomeDoProjeto> nomesDosProjetos = NomeDoProjeto.distintos(comAcoes.stream()
                .filter(projeto -> comBloco.contains(projeto) || comAviso.contains(projeto.id())).toList());
        List<Dia.Bloco> blocos = comBloco.stream().map(projeto -> {
            List<Contagem> linhas = contagens.getOrDefault(projeto.id(), List.of()).stream()
                    .sorted(Comparator.comparing(Contagem::linha)).toList();
            List<String> nomes = sites.getOrDefault(projeto.id(), List.of());
            int inteiras = linhas.size() > MAIS_LINHAS ? MAIS_LINHAS - 1 : linhas.size();
            return new Dia.Bloco(projeto.id(), nomesDosProjetos.get(projeto.id()),
                    linhas.stream().limit(inteiras).map(linha -> new Dia.Frase(linha.linha(), Frases.resumo(linha, nomes), linha)).toList(),
                    linhas.stream().skip(inteiras).map(linha -> new Dia.Frase(linha.linha(), Frases.pedaco(linha, nomes), linha)).toList(),
                    comFora.contains(projeto.id()));
        }).toList();
        return new Dia(data, atencao(contados, nomesDosProjetos), blocos, contagens.isEmpty() ? semResumo(periodo) : Dia.Conteudo.RESUMO, vizinhos(periodo));
    }

    /** Pula de um dia com ações para o próximo: no máximo uma consulta por dia do mês, tenha ele quantas ações tiver. */
    @Transactional("transacaoDeLeitura")
    public Mes mes(YearMonth mes) {
        Instant inicio = calendario.periodo(mes.atDay(1)).inicio();
        Instant fim = calendario.periodo(mes.atEndOfMonth()).fim();
        Set<LocalDate> comAcoes = new HashSet<>();
        Optional<Instant> proxima = acoes.primeiraDesde(inicio);
        while (proxima.isPresent() && proxima.get().isBefore(fim)) {
            LocalDate dia = calendario.dia(proxima.get());
            comAcoes.add(dia);
            proxima = acoes.primeiraDesde(calendario.periodo(dia).fim());
        }
        return new Mes(mes, comAcoes, acoes.ultimaAntesDe(inicio).map(calendario::dia).orElse(null),
                proxima.map(calendario::dia).orElse(null));
    }

    private List<Dia.ItemDeAtencao> atencao(List<AvisoContado> contados, Map<Long, NomeDoProjeto> nomes) {
        return contados.stream().sorted(Comparator.comparing(AvisoContado::aviso)).map(aviso -> new Dia.ItemDeAtencao(aviso.projeto(),
                nomes.get(aviso.projeto()), aviso.aviso(), FrasesDeAvisos.frase(aviso, calendario.hora(aviso.ultimo())))).toList();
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
}
