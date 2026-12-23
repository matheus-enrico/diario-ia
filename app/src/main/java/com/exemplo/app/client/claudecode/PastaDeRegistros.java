package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Chave;
import com.exemplo.app.model.Erro;
import com.exemplo.app.model.LinhaLida;
import com.exemplo.app.model.PosicaoLida;
import com.exemplo.app.model.Trecho;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A pasta em que o Claude Code grava os registros. Aqui só se lê. */
public class PastaDeRegistros {

    private static final Logger LOG = LoggerFactory.getLogger(PastaDeRegistros.class);
    private static final int LINHAS_POR_TRECHO = 500;
    private static final int BYTES_POR_TRECHO = 4 * 1024 * 1024;
    private static final int BLOCO = 64 * 1024;
    private static final int COMECO = 4096;

    private final Path raiz;
    private final Tradutor tradutor = new Tradutor();

    public PastaDeRegistros(Path raiz) {
        this.raiz = raiz;
    }

    /** Todos os arquivos .jsonl, do mais antigo para o mais novo. */
    public List<Registro> registros() throws IOException {
        List<Registro> achados = new ArrayList<>();
        Files.walkFileTree(raiz.toRealPath(), new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path arquivo, BasicFileAttributes atributos) {
                if (atributos.isRegularFile() && arquivo.getFileName().toString().endsWith(".jsonl")) {
                    achados.add(new Registro(arquivo, atributos.lastModifiedTime()));
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path arquivo, IOException erro) {
                LOG.warn("Não consegui olhar um item da pasta de registros: {}", Erro.resumo(erro));
                return FileVisitResult.CONTINUE;
            }
        });
        achados.sort(Comparator.comparing(Registro::alteracao).thenComparing(Registro::caminho));
        return achados;
    }

    /**
     * Lê as linhas inteiras que vêm depois da posição, até o limite de um trecho. Sem nada novo, a posição devolvida é
     * igual à recebida. Arquivo que encolheu ou cujo começo mudou é lido do início.
     */
    public Trecho le(Registro registro, PosicaoLida anterior) throws IOException {
        try (FileChannel canal = FileChannel.open(registro.caminho(),
                Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))) {
            PosicaoLida partida = mesmoArquivo(canal, anterior) ? anterior : PosicaoLida.inicio(anterior.arquivo());
            List<byte[]> linhas = linhasInteiras(canal, partida.posicao());
            long posicao = partida.posicao() + linhas.stream().mapToLong(linha -> linha.length + 1L).sum();
            byte[] comeco = comeco(canal, (int) Math.min(posicao, COMECO));
            return new Trecho(traduz(registro, partida.linhas(), linhas), new PosicaoLida(anterior.arquivo(), posicao,
                    partida.linhas() + linhas.size(), comeco.length, Chave.de(comeco)));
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

    /** O que vier depois da última quebra de linha fica de fora: a linha ainda está sendo escrita. */
    private static List<byte[]> linhasInteiras(FileChannel canal, long inicio) throws IOException {
        List<byte[]> linhas = new ArrayList<>();
        ByteArrayOutputStream aberta = new ByteArrayOutputStream();
        ByteBuffer bloco = ByteBuffer.allocate(BLOCO);
        long lido = 0;
        while (linhas.size() < LINHAS_POR_TRECHO && (lido < BYTES_POR_TRECHO || linhas.isEmpty())) {
            int quantos = canal.read(bloco.clear(), inicio + lido);
            if (quantos < 0) {
                break;
            }
            lido += quantos;
            separa(bloco.array(), quantos, aberta, linhas);
        }
        return linhas;
    }

    private static void separa(byte[] bloco, int quantos, ByteArrayOutputStream aberta, List<byte[]> linhas) {
        int comeco = 0;
        for (int i = 0; i < quantos && linhas.size() < LINHAS_POR_TRECHO; i++) {
            if (bloco[i] == '\n') {
                aberta.write(bloco, comeco, i - comeco);
                linhas.add(aberta.toByteArray());
                aberta.reset();
                comeco = i + 1;
            }
        }
        aberta.write(bloco, comeco, quantos - comeco);
    }

    private List<LinhaLida> traduz(Registro registro, long lidasAntes, List<byte[]> linhas) {
        List<LinhaLida> traduzidas = new ArrayList<>();
        long numero = lidasAntes;
        for (byte[] linha : linhas) {
            numero++;
            try {
                tradutor.traduz(linha).ifPresent(traduzidas::add);
            } catch (LinhaInvalida e) {
                LOG.warn("Linha pulada, sem o formato esperado: arquivo {}, linha {}", registro.nome(), numero);
            }
        }
        return traduzidas;
    }
}
