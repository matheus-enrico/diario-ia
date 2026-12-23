package com.exemplo.app.service.leitura;

import com.exemplo.app.client.claudecode.PastaDeRegistros;
import com.exemplo.app.client.claudecode.Registro;
import com.exemplo.app.model.Erro;
import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.Lote;
import com.exemplo.app.model.Pasta;
import com.exemplo.app.model.PosicaoLida;
import com.exemplo.app.model.Trecho;
import com.exemplo.app.repository.Gravador;
import com.exemplo.app.repository.PosicaoRepository;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Uma leitura dos registros: só o que entrou neles desde a anterior. */
@Service
public class Rodada {

    private static final Logger LOG = LoggerFactory.getLogger(Rodada.class);

    private final PastaDeRegistros pasta;
    private final PosicaoRepository posicoes;
    private final Gravador gravador;

    public Rodada(PastaDeRegistros pasta, PosicaoRepository posicoes, Gravador gravador) {
        this.pasta = pasta;
        this.posicoes = posicoes;
        this.gravador = gravador;
    }

    public synchronized void executa() {
        try {
            pasta.registros().forEach(this::leAteOFim);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Não consegui abrir a pasta de registros. Tento de novo na próxima rodada. {}", Erro.resumo(e));
        }
    }

    private void leAteOFim(Registro registro) {
        try {
            PosicaoLida posicao = posicoes.de(registro.chave());
            Trecho trecho = pasta.le(registro, posicao);
            while (!trecho.posicao().equals(posicao)) {
                gravador.grava(lote(trecho));
                posicao = trecho.posicao();
                trecho = pasta.le(registro, posicao);
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("O arquivo {} fica para a próxima rodada. {}", registro.nome(), Erro.resumo(e));
        }
    }

    private static Lote lote(Trecho trecho) {
        return new Lote(trecho.linhas().stream().map(Rodada::linha).toList(), trecho.posicao());
    }

    private static Lote.Linha linha(LinhaLida lida) {
        return new Lote.Linha(lida.sessao(), lida.instante(), lida.deSubagente(), lida.pasta().map(Pasta::de),
                lida.usos());
    }
}
