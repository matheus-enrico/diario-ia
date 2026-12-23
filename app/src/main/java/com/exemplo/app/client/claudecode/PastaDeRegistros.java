package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Chave;
import com.exemplo.app.model.Erro;
import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.PosicaoLida;
import com.exemplo.app.model.ProblemaDaPasta;
import com.exemplo.app.model.Trecho;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A pasta em que o Claude Code grava os registros. Aqui só se lê. */
public class PastaDeRegistros {

    private static final Logger LOG = LoggerFactory.getLogger(PastaDeRegistros.class);
    private static final int COMECO = 4096;

    private final Path raiz;
    private final Tradutor tradutor = new Tradutor();

    public PastaDeRegistros(Path raiz) {
        this.raiz = raiz.toAbsolutePath();
    }

    /** A pasta procurada, como foi configurada. */
    public Path caminho() {
        return raiz;
    }

    /** Todos os arquivos .jsonl, do mais antigo para o mais novo. */
    public Achados registros() {
        try {
            Path pasta = raiz.toRealPath();
            if (!atributos(pasta).isDirectory()) {
                return Achados.nenhum(ProblemaDaPasta.NAO_EXISTE);
            }
            Varredura varredura = new Varredura();
            Files.walkFileTree(pasta, varredura);
            return varredura.achados();
        } catch (AccessDeniedException e) {
            LOG.debug("Pasta de registros fechada: {}", Erro.resumo(e));
            return Achados.nenhum(ProblemaDaPasta.SEM_PERMISSAO);
        } catch (IOException e) {
            LOG.debug("Pasta de registros não encontrada: {}", Erro.resumo(e));
            return Achados.nenhum(ProblemaDaPasta.NAO_EXISTE);
        }
    }

    /**
     * Lê as linhas inteiras que vêm depois da posição, até o limite de um trecho. Sem nada novo, a posição devolvida é
     * igual à recebida. Arquivo que encolheu ou cujo começo mudou é lido do início.
     */
    public Trecho le(Registro registro, PosicaoLida anterior) throws IOException {
        // Antes de abrir: abrir uma fila esperaria para sempre alguém escrever nela.
        confere(atributos(registro.caminho()).isRegularFile());
        try (FileChannel canal = FileChannel.open(registro.caminho(),
                Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))) {
            // NOFOLLOW_LINKS só olha o arquivo: uma pasta do caminho pode ter virado atalho depois de achada.
            confere(registro.caminho().toRealPath().equals(registro.caminho()));
            PosicaoLida partida = mesmoArquivo(canal, anterior) ? anterior : PosicaoLida.inicio(anterior.arquivo());
            SeparadorDeLinhas lido = SeparadorDeLinhas.le(canal, partida.posicao());
            byte[] comeco = comeco(canal, (int) Math.min(lido.fim(), COMECO));
            return new Trecho(traduz(registro, partida.linhas(), lido.linhas()), new PosicaoLida(anterior.arquivo(),
                    lido.fim(), partida.linhas() + lido.linhas().size(), comeco.length, Chave.de(comeco)));
        }
    }

    private static BasicFileAttributes atributos(Path caminho) throws IOException {
        return Files.readAttributes(caminho, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    private static void confere(boolean mesmo) throws IOException {
        if (!mesmo) {
            throw new FileSystemException("o arquivo foi trocado depois de achado");
        }
    }

    private static boolean mesmoArquivo(FileChannel canal, PosicaoLida anterior) throws IOException {
        return canal.size() >= anterior.posicao()
                && Chave.de(comeco(canal, anterior.inicioTamanho())).equals(anterior.inicioResumo());
    }

    private static byte[] comeco(FileChannel canal, int tamanho) throws IOException {
        ByteBuffer bytes = ByteBuffer.allocate(tamanho);
        int lidos = 0;
        while (bytes.hasRemaining() && lidos >= 0) {
            lidos = canal.read(bytes, bytes.position());
        }
        return Arrays.copyOf(bytes.array(), bytes.position());
    }

    private List<LinhaLida> traduz(Registro registro, long lidasAntes, List<SeparadorDeLinhas.Linha> linhas) {
        List<LinhaLida> traduzidas = new ArrayList<>();
        long numero = lidasAntes;
        for (SeparadorDeLinhas.Linha linha : linhas) {
            numero++;
            if (linha.enorme()) {
                LOG.warn("Linha pulada, com mais de 20 MB: arquivo {}, linha {}", registro.nome(), numero);
                continue;
            }
            try {
                tradutor.traduz(numero, linha.conteudo()).ifPresent(traduzidas::add);
            } catch (LinhaInvalida e) {
                LOG.warn("Linha pulada, sem o formato esperado: arquivo {}, linha {}", registro.nome(), numero);
            }
        }
        return traduzidas;
    }
}
