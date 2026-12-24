package com.exemplo.app.service.leitura;

import com.exemplo.app.client.claudecode.Achados;
import com.exemplo.app.client.claudecode.PastaDeRegistros;
import com.exemplo.app.client.claudecode.Registro;
import com.exemplo.app.model.Acao;
import com.exemplo.app.model.Erro;
import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.LinhaRecusada;
import com.exemplo.app.model.Lote;
import com.exemplo.app.model.Mensagem;
import com.exemplo.app.model.Pasta;
import com.exemplo.app.model.PosicaoLida;
import com.exemplo.app.model.ProblemaDaPasta;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.TextoMontado;
import com.exemplo.app.model.Trecho;
import com.exemplo.app.model.Uso;
import com.exemplo.app.repository.Gravador;
import com.exemplo.app.repository.PosicaoRepository;
import com.exemplo.app.service.comando.Classificador;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Uma leitura dos registros: só o que entrou neles desde a anterior. */
@Service
public class Rodada {

    private static final Logger LOG = LoggerFactory.getLogger(Rodada.class);

    private static final TextoCru CASA = new TextoCru(System.getProperty("user.home"));

    private final PastaDeRegistros pasta;
    private final PosicaoRepository posicoes;
    private final Gravador gravador;

    /** Escrita só pela rodada e lida pelas páginas, que não esperam por ela. */
    private volatile Situacao situacao = new Situacao.Procurando();
    private boolean jaLeuTudo;

    public Rodada(PastaDeRegistros pasta, PosicaoRepository posicoes, Gravador gravador) {
        this.pasta = pasta;
        this.posicoes = posicoes;
        this.gravador = gravador;
    }

    public Situacao situacao() {
        return situacao;
    }

    public synchronized void executa() {
        Achados achados = pasta.registros();
        achados.problema().ifPresentOrElse(this::contaOProblema, () -> le(achados.registros()));
    }

    private void contaOProblema(ProblemaDaPasta problema) {
        Situacao nova = new Situacao.SemRegistros(problema, pasta.caminho());
        if (!nova.equals(situacao)) {
            LOG.warn("Nenhum registro para ler em {}: {}. Tento de novo a cada rodada.", pasta.caminho(), problema);
        }
        situacao = nova;
    }

    private void le(List<Registro> registros) {
        int lidos = 0;
        for (Registro registro : registros) {
            situacao = jaLeuTudo ? new Situacao.EmDia() : new Situacao.Lendo(lidos, registros.size());
            leAteOFim(registro);
            lidos++;
        }
        jaLeuTudo = true;
        situacao = new Situacao.EmDia();
    }

    private void leAteOFim(Registro registro) {
        try {
            PosicaoLida posicao = posicoes.de(registro.chave());
            Trecho trecho = pasta.le(registro, posicao);
            while (!trecho.posicao().equals(posicao)) {
                grava(registro, lote(trecho));
                posicao = trecho.posicao();
                trecho = pasta.le(registro, posicao);
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("O arquivo {} fica para a próxima rodada. {}", registro.nome(), Erro.resumo(e));
        }
    }

    private void grava(Registro registro, Lote lote) {
        try {
            gravador.grava(lote);
        } catch (LinhaRecusada e) {
            LOG.debug("Refaço o lote linha a linha. {}", Erro.resumo(e));
            gravador.gravaPulandoRecusadas(lote).forEach(numero ->
                    LOG.warn("Linha pulada, recusada pelo banco: arquivo {}, linha {}", registro.nome(), numero));
        }
    }

    private static Lote lote(Trecho trecho) {
        return new Lote(trecho.linhas().stream().map(Rodada::linha).toList(), trecho.posicao());
    }

    private static Lote.Linha linha(LinhaLida lida) {
        return new Lote.Linha(lida.numero(), lida.sessao(), lida.instante(), lida.deSubagente(),
                lida.pasta().map(Pasta::de), lida.usos().stream().map(Rodada::acao).toList(), lida.retornos(),
                lida.fala().map(Mensagem::de));
    }

    private static Acao acao(Uso uso) {
        if (!uso.comando()) {
            return Acao.de(uso);
        }
        TextoMontado.Fontes fontes = new TextoMontado.Fontes(uso.detalhe(), uso.pasta().orElse(new TextoCru("")), CASA);
        return Acao.de(uso, Classificador.classifica(fontes), fontes);
    }
}
