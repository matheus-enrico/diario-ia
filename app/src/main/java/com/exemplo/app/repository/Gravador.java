package com.exemplo.app.repository;

import com.exemplo.app.model.Acao;
import com.exemplo.app.model.Chave;
import com.exemplo.app.model.Efeito;
import com.exemplo.app.model.Identificador;
import com.exemplo.app.model.LinhaRecusada;
import com.exemplo.app.model.Lote;
import com.exemplo.app.model.Mensagem;
import com.exemplo.app.model.Pasta;
import com.exemplo.app.model.PosicaoLida;
import com.exemplo.app.model.Retorno;
import com.exemplo.app.model.Suspeita;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/** A única classe que grava no banco. */
@Repository
public class Gravador {

    private static final int GRUPO_DO_ERRO = 0xff;

    private final JdbcClient banco;
    private final TransactionTemplate cadaLinha;

    public Gravador(@Qualifier("gravacao") JdbcClient banco, PlatformTransactionManager transacoes) {
        this.banco = banco;
        this.cadaLinha = new TransactionTemplate(transacoes);
        this.cadaLinha.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    /**
     * Ou entra tudo, ou nada.
     *
     * @throws LinhaRecusada se uma das linhas nunca vai entrar
     */
    @Transactional
    public void grava(Lote lote) {
        lote.linhas().forEach(this::grava);
        gravaPosicao(lote.posicao());
    }

    /** Desfaz só as linhas recusadas e grava o resto. Outra falha desfaz tudo. Devolve os números das que pulou. */
    @Transactional
    public List<Long> gravaPulandoRecusadas(Lote lote) {
        List<Long> puladas = new ArrayList<>();
        for (Lote.Linha linha : lote.linhas()) {
            try {
                cadaLinha.executeWithoutResult(situacao -> grava(linha));
            } catch (LinhaRecusada e) {
                puladas.add(linha.numero());
            }
        }
        gravaPosicao(lote.posicao());
        return puladas;
    }

    private void grava(Lote.Linha linha) {
        try {
            linha.pasta().ifPresentOrElse(pasta -> gravaSessao(linha, pasta), () -> gravaSessaoSemPasta(linha.sessao()));
            linha.acoes().forEach(acao -> gravaAcao(acao, linha));
            linha.retornos().forEach(this::gravaResultado);
            linha.mensagem().ifPresent(mensagem -> gravaMensagem(mensagem, linha));
        } catch (DataAccessException e) {
            throw foiRestricao(e) ? new LinhaRecusada(e) : e;
        }
    }

    /** Disco cheio ou banco ocupado passam: a mesma linha entra depois. Restrição, não. */
    private static boolean foiRestricao(DataAccessException erro) {
        return erro.getMostSpecificCause() instanceof SQLiteException sqlite
                && (sqlite.getResultCode().code & GRUPO_DO_ERRO) == SQLiteErrorCode.SQLITE_CONSTRAINT.code;
    }

    /**
     * O projeto da sessão é o da linha mais antiga que tem pasta, e linha de subagente só vale se não houver outra. No
     * empate de horário vale a menor chave. Nada disso depende de qual linha foi lida primeiro.
     */
    private void gravaSessao(Lote.Linha linha, Pasta pasta) {
        banco.sql("INSERT INTO projeto (chave, pasta) VALUES (:chave, :pasta) ON CONFLICT (chave) DO NOTHING")
                .param("chave", pasta.chave().valor())
                .param("pasta", pasta.caminho().valor())
                .update();
        banco.sql("""
                INSERT INTO sessao (codigo, projeto, inicio, de_subagente)
                VALUES (:codigo, (SELECT id FROM projeto WHERE chave = :chave), :inicio, :subagente)
                ON CONFLICT (codigo) DO UPDATE
                SET projeto = excluded.projeto, inicio = excluded.inicio, de_subagente = excluded.de_subagente
                WHERE sessao.inicio IS NULL
                   OR (excluded.de_subagente, excluded.inicio, :chave)
                    < (sessao.de_subagente, sessao.inicio, (SELECT chave FROM projeto WHERE id = sessao.projeto))
                """)
                .param("codigo", linha.sessao().valor())
                .param("chave", pasta.chave().valor())
                .param("inicio", linha.instante().toEpochMilli())
                .param("subagente", linha.deSubagente() ? 1 : 0)
                .update();
    }

    private void gravaSessaoSemPasta(Identificador sessao) {
        banco.sql("""
                INSERT INTO sessao (codigo, projeto, inicio, de_subagente)
                VALUES (:codigo, (SELECT id FROM projeto WHERE pasta = ''), NULL, 0)
                ON CONFLICT (codigo) DO NOTHING
                """)
                .param("codigo", sessao.valor())
                .update();
    }

    /** Só a primeira cópia lida vale: em outra pasta, o mesmo caminho relativo pareceria ser outro arquivo. */
    private void gravaAcao(Acao acao, Lote.Linha linha) {
        int novas = banco.sql("""
                INSERT INTO acao (codigo, sessao, instante, detalhe, saida_escondida)
                VALUES (:codigo, (SELECT id FROM sessao WHERE codigo = :sessao), :instante, :detalhe, :escondida)
                ON CONFLICT (codigo) DO NOTHING
                """)
                .param("codigo", acao.codigo().valor())
                .param("sessao", linha.sessao().valor())
                .param("instante", linha.instante().toEpochMilli())
                .param("detalhe", acao.detalhe().valor())
                .param("escondida", acao.saidaEscondida() ? 1 : 0)
                .update();
        if (novas > 0) {
            acao.efeitos().forEach(efeito -> gravaEfeito(acao.codigo(), efeito));
            acao.suspeitas().forEach(suspeita -> gravaSuspeita(acao.codigo(), suspeita));
        }
    }

    private void gravaEfeito(Identificador acao, Efeito efeito) {
        banco.sql("""
                INSERT INTO efeito (acao, tipo, chave, alvo)
                VALUES ((SELECT id FROM acao WHERE codigo = :codigo), :tipo, :chave, :alvo)
                """)
                .param("codigo", acao.valor())
                .param("tipo", nome(efeito.tipo()))
                .param("chave", efeito.chave() == null ? "" : efeito.chave().valor())
                .param("alvo", efeito.alvo() == null ? "" : efeito.alvo().valor())
                .update();
    }

    private void gravaSuspeita(Identificador acao, Suspeita suspeita) {
        banco.sql("""
                INSERT INTO suspeita (acao, aviso, chave, alvo, pastas, so_se_criou)
                VALUES ((SELECT id FROM acao WHERE codigo = :codigo), :aviso, :chave, :alvo, :pastas, :soSeCriou)
                """)
                .param("codigo", acao.valor())
                .param("aviso", nome(suspeita.aviso()))
                .param("chave", suspeita.chave().valor())
                .param("alvo", suspeita.alvo().valor())
                .param("pastas", suspeita.pastas().stream().map(Chave::valor).collect(Collectors.joining(" ")))
                .param("soSeCriou", suspeita.soSeCriou() ? 1 : 0)
                .update();
    }

    /** Se duas cópias do mesmo resultado contarem coisas diferentes, a escolha não depende de qual foi lida primeiro. */
    private void gravaResultado(Retorno retorno) {
        banco.sql("""
                INSERT INTO resultado (acao, situacao, criou, testes) VALUES (:acao, :situacao, :criou, :testes)
                ON CONFLICT (acao) DO UPDATE
                SET situacao = min(situacao, excluded.situacao), criou = max(criou, excluded.criou),
                    testes = coalesce(min(testes, excluded.testes), testes, excluded.testes)
                """)
                .param("acao", retorno.acao().valor())
                .param("situacao", nome(retorno.resultado()))
                .param("criou", retorno.criou() ? 1 : 0)
                .param("testes", retorno.testes() == null ? null : nome(retorno.testes()))
                .update();
    }

    /** Vale a primeira cópia lida. O gatilho do banco põe a mensagem na busca. */
    private void gravaMensagem(Mensagem mensagem, Lote.Linha linha) {
        banco.sql("""
                INSERT INTO mensagem (codigo, sessao, instante, autor, texto)
                VALUES (:codigo, (SELECT id FROM sessao WHERE codigo = :sessao), :instante, :autor, :texto)
                ON CONFLICT (codigo) DO NOTHING
                """)
                .param("codigo", mensagem.codigo().valor())
                .param("sessao", linha.sessao().valor())
                .param("instante", linha.instante().toEpochMilli())
                .param("autor", nome(mensagem.autor()))
                .param("texto", mensagem.texto().valor())
                .update();
    }

    private static String nome(Enum<?> valor) {
        return valor.name().toLowerCase(Locale.ROOT);
    }

    private void gravaPosicao(PosicaoLida posicao) {
        banco.sql("""
                INSERT INTO arquivo_lido (chave, posicao, linhas, inicio_tamanho, inicio_resumo)
                VALUES (:chave, :posicao, :linhas, :tamanho, :resumo)
                ON CONFLICT (chave) DO UPDATE
                SET posicao = excluded.posicao, linhas = excluded.linhas,
                    inicio_tamanho = excluded.inicio_tamanho, inicio_resumo = excluded.inicio_resumo
                """)
                .param("chave", posicao.arquivo().valor())
                .param("posicao", posicao.posicao())
                .param("linhas", posicao.linhas())
                .param("tamanho", posicao.inicioTamanho())
                .param("resumo", posicao.inicioResumo().valor())
                .update();
    }
}
