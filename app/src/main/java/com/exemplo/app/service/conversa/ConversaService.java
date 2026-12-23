package com.exemplo.app.service.conversa;

import com.exemplo.app.model.MensagemGuardada;
import com.exemplo.app.repository.MensagemRepository;
import com.exemplo.app.repository.ProjetoRepository;
import com.exemplo.app.service.diario.Calendario;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Abre a conversa em volta de uma mensagem. */
@Service
public class ConversaService {

    private final MensagemRepository mensagens;
    private final ProjetoRepository projetos;
    private final Calendario calendario;

    public ConversaService(MensagemRepository mensagens, ProjetoRepository projetos, Calendario calendario) {
        this.mensagens = mensagens;
        this.projetos = projetos;
        this.calendario = calendario;
    }

    /** Até tantas mensagens antes e depois da escolhida. Vazia se a sessão não existe ou se a mensagem não é dela. */
    @Transactional("transacaoDeLeitura")
    public Optional<Conversa> emVolta(String sessao, String mensagem, int antes, int depois) {
        return mensagens.da(sessao, mensagem).map(escolhida -> {
            // Uma a mais de cada lado, só para saber se há mais.
            List<MensagemGuardada> anteriores = mensagens.antes(sessao, escolhida, antes + 1);
            List<MensagemGuardada> seguintes = mensagens.depois(sessao, escolhida, depois + 1);
            List<Conversa.Item> itens = new ArrayList<>();
            anteriores.stream().limit(antes).toList().reversed().forEach(outra -> itens.add(item(outra, false)));
            itens.add(item(escolhida, true));
            seguintes.stream().limit(depois).forEach(outra -> itens.add(item(outra, false)));
            return new Conversa(NomeDoProjeto.de(projetos.daSessao(sessao)), itens, anteriores.size() > antes,
                    seguintes.size() > depois);
        });
    }

    private Conversa.Item item(MensagemGuardada mensagem, boolean escolhida) {
        return new Conversa.Item(mensagem.codigo(), mensagem.autor(), calendario.momento(mensagem.instante()),
                mensagem.texto(), escolhida);
    }
}
