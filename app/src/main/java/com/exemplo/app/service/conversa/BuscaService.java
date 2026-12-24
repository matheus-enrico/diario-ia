package com.exemplo.app.service.conversa;

import com.exemplo.app.model.MensagemAchada;
import com.exemplo.app.model.Projeto;
import com.exemplo.app.repository.MensagemRepository;
import com.exemplo.app.repository.MensagemRepository.Filtro;
import com.exemplo.app.repository.MensagemRepository.Marcas;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.service.diario.Calendario;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Acha mensagens antigas pelas palavras. */
@Service
public class BuscaService {

    private static final int POR_PAGINA = 20;
    private static final int MAIS_LETRAS = 200;

    private final MensagemRepository mensagens;
    private final ProjetoRepository projetos;
    private final Calendario calendario;

    public BuscaService(MensagemRepository mensagens, ProjetoRepository projetos, Calendario calendario) {
        this.mensagens = mensagens;
        this.projetos = projetos;
        this.calendario = calendario;
    }

    /** Os projetos que dá para escolher, pelo código. */
    @Transactional("transacaoDeLeitura")
    public Map<Long, NomeDoProjeto> projetos() {
        return NomeDoProjeto.distintos(projetos.todos());
    }

    /** Os que têm este nome, ou esta pasta. O nome também vale como a página mostra os repetidos: "loja (/home/ana/loja)". */
    @Transactional("transacaoDeLeitura")
    public List<Long> projetosChamados(String nome) {
        return projetos.todos().stream().filter(projeto -> {
            NomeDoProjeto dele = NomeDoProjeto.de(projeto);
            return nome.equals(dele.nome()) || nome.equals(dele.caminho()) || nome.equals(dele.nome() + " (" + dele.caminho() + ")");
        }).map(Projeto::id).toList();
    }

    @Transactional("transacaoDeLeitura")
    public Busca busca(Busca.Pedido pedido) {
        String texto = pedido.texto().strip();
        if (texto.codePointCount(0, texto.length()) > MAIS_LETRAS) {
            return new Busca.Recusada(Busca.Problema.TEXTO_LONGO);
        }
        String consulta = Consulta.de(texto);
        if (consulta.isEmpty()) {
            return new Busca.Recusada(Busca.Problema.SEM_PALAVRA);
        }
        if (pedido.inicio() != null && pedido.fim() != null && pedido.fim().isBefore(pedido.inicio())) {
            return new Busca.Recusada(Busca.Problema.DATAS_TROCADAS);
        }
        Filtro filtro = new Filtro(consulta, pedido.projeto(),
                pedido.inicio() == null ? null : calendario.periodo(pedido.inicio()).inicio(),
                pedido.fim() == null ? null : calendario.periodo(pedido.fim()).fim());
        Marcas marcas = Trecho.marcas();
        List<MensagemAchada> achadas = mensagens.busca(filtro, marcas, POR_PAGINA, (pedido.pagina() - 1L) * POR_PAGINA);
        Map<Long, NomeDoProjeto> nomes = projetos();
        int total = achadas.isEmpty() ? 0 : achadas.getFirst().total();
        return new Busca.Achadas(achadas.stream().map(achada -> new Busca.Item(achada.codigo(), achada.sessao(),
                nomes.get(achada.projeto()), achada.autor(), calendario.momento(achada.instante()),
                Trecho.pedacos(achada.trecho(), marcas))).toList(), total, Math.ceilDiv(total, POR_PAGINA));
    }
}
