package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.exemplo.app.model.AcaoGuardada;
import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Linha;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.Resultado;
import com.exemplo.app.model.SiteAcessado;
import com.exemplo.app.model.Tipo;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.repository.ResumoRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** As ações por trás de uma linha do resumo. */
@Service
public class DetalhesService {

    private static final int POR_PAGINA = 100;

    private final ProjetoRepository projetos;
    private final ResumoRepository resumo;
    private final Calendario calendario;

    public DetalhesService(ProjetoRepository projetos, ResumoRepository resumo, Calendario calendario) {
        this.projetos = projetos;
        this.resumo = resumo;
        this.calendario = calendario;
    }

    @Transactional("transacaoDeLeitura")
    public boolean existe(long projeto) {
        return projetos.por(projeto).isPresent();
    }

    /**
     * Vazio se o projeto não existe, ou se não há essa página.
     *
     * @param linha nula para tudo o que ficou fora da contagem
     */
    @Transactional("transacaoDeLeitura")
    public Optional<Detalhes> detalhes(LocalDate data, long projeto, Linha linha, int pagina) {
        Periodo periodo = calendario.periodo(data);
        List<Entrada> entradas = entradas(periodo, projeto, linha);
        int paginas = Math.max(1, Math.ceilDiv(entradas.size(), POR_PAGINA));
        if (pagina > paginas) {
            return Optional.empty();
        }
        List<Entrada> daPagina = entradas.stream().skip((pagina - 1L) * POR_PAGINA).limit(POR_PAGINA).toList();
        return projetos.por(projeto).map(achado -> {
            Optional<Contagem> contagem = resumo.contagens(periodo).stream()
                    .filter(outra -> outra.projeto() == projeto && outra.linha() == linha).findFirst();
            List<String> sites = resumo.sites(periodo).stream()
                    .filter(site -> site.projeto() == projeto).map(SiteAcessado::site).toList();
            return new Detalhes(data, NomeDoProjeto.de(achado), contagem.map(quanto -> Frases.resumo(quanto, sites)).orElse(null),
                    contagem.map(Frases::quantidade).orElse(null), itens(daPagina), pagina, paginas);
        });
    }

    /** Uma ação na lista, na ordem em que aparece. A que faria várias coisas e não conta é uma só, com todos os tipos. */
    private record Entrada(Detalhes.Grupo grupo, AcaoGuardada acao, List<Tipo> tipos) {
    }

    private List<Entrada> entradas(Periodo periodo, long projeto, Linha linha) {
        List<Entrada> entradas = new ArrayList<>();
        if (linha != null) {
            porUnidade(resumo.acoes(periodo, projeto, linha)).forEach(daUnidade -> daUnidade.forEach(acao ->
                    entradas.add(new Entrada(Detalhes.Grupo.CONTADA, acao, List.of(acao.tipo())))));
        }
        porUnidade(resumo.foraDaContagem(periodo, projeto, linha)).forEach(daAcao -> {
            AcaoGuardada acao = daAcao.getFirst();
            entradas.add(new Entrada(acao.resultado() == Resultado.NAO_EXECUTADA ? Detalhes.Grupo.NAO_EXECUTADA
                    : Detalhes.Grupo.SEM_SUCESSO, acao, daAcao.stream().map(AcaoGuardada::tipo).sorted().toList()));
        });
        return entradas;
    }

    /** Na ordem da primeira ação de cada uma. */
    private static Collection<List<AcaoGuardada>> porUnidade(List<AcaoGuardada> acoes) {
        return acoes.stream().collect(groupingBy(AcaoGuardada::unidade, LinkedHashMap::new, toList())).values();
    }

    private List<Detalhes.Item> itens(List<Entrada> entradas) {
        return entradas.stream()
                .collect(groupingBy(entrada -> entrada.grupo() + entrada.acao().unidade(), LinkedHashMap::new, toList()))
                .values().stream().map(doItem -> new Detalhes.Item(doItem.getFirst().grupo(), alvo(doItem.getFirst().acao()),
                        doItem.stream().map(this::acao).toList()))
                .toList();
    }

    private static String alvo(AcaoGuardada acao) {
        return acao.alvo().isEmpty() ? null : acao.alvo();
    }

    private Detalhes.AcaoDoItem acao(Entrada entrada) {
        AcaoGuardada acao = entrada.acao();
        return new Detalhes.AcaoDoItem(calendario.hora(acao.instante()), entrada.tipos(),
                acao.detalhe().equals(acao.alvo()) ? null : acao.detalhe(), acao.resultado());
    }
}
