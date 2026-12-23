package com.exemplo.app.service.diario;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.exemplo.app.model.AcaoGuardada;
import com.exemplo.app.model.Contagem;
import com.exemplo.app.model.Linha;
import com.exemplo.app.model.Periodo;
import com.exemplo.app.model.SiteAcessado;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.repository.ResumoRepository;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** As ações por trás de uma linha do resumo. */
@Service
public class DetalhesService {

    private final ProjetoRepository projetos;
    private final ResumoRepository resumo;
    private final Calendario calendario;

    public DetalhesService(ProjetoRepository projetos, ResumoRepository resumo, Calendario calendario) {
        this.projetos = projetos;
        this.resumo = resumo;
        this.calendario = calendario;
    }

    /** Vazio se o projeto não existe. */
    @Transactional("transacaoDeLeitura")
    public Optional<Detalhes> detalhes(LocalDate data, long projeto, Linha linha) {
        return projetos.por(projeto).map(achado -> {
            Periodo periodo = calendario.periodo(data);
            Optional<Contagem> contagem = resumo.contagens(periodo).stream()
                    .filter(outra -> outra.projeto() == projeto && outra.linha() == linha).findFirst();
            List<String> sites = resumo.sites(periodo).stream()
                    .filter(site -> site.projeto() == projeto).map(SiteAcessado::site).toList();
            return new Detalhes(data, NomeDoProjeto.de(achado),
                    contagem.map(quanto -> Frases.resumo(quanto, sites)).orElse(null),
                    contagem.map(Frases::quantidade).orElse(null),
                    itens(resumo.acoes(periodo, projeto, linha)));
        });
    }

    /** Um item por unidade contada, na ordem da primeira ação de cada uma. */
    private List<Detalhes.Item> itens(List<AcaoGuardada> acoes) {
        return acoes.stream().collect(groupingBy(AcaoGuardada::unidade, LinkedHashMap::new, toList())).values().stream()
                .map(daUnidade -> new Detalhes.Item(alvo(daUnidade.getFirst()), daUnidade.stream().map(this::acao).toList()))
                .toList();
    }

    private static String alvo(AcaoGuardada acao) {
        return acao.alvo().isEmpty() ? null : acao.alvo();
    }

    private Detalhes.AcaoDoItem acao(AcaoGuardada acao) {
        return new Detalhes.AcaoDoItem(calendario.hora(acao.instante()), acao.tipo(),
                acao.detalhe().equals(acao.alvo()) ? null : acao.detalhe(), acao.resultado());
    }
}
