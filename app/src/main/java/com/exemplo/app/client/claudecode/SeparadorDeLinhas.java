package com.exemplo.app.client.claudecode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê em blocos e separa as linhas inteiras de um trecho. A que passa do limite é jogada fora enquanto é lida. O que vier
 * depois da última quebra fica de fora: a linha ainda está sendo escrita.
 */
final class SeparadorDeLinhas {

    static final int MAIOR_LINHA = 20 * 1024 * 1024;

    private static final int LINHAS_POR_TRECHO = 500;
    private static final int BYTES_POR_TRECHO = 4 * 1024 * 1024;
    private static final int BLOCO = 64 * 1024;

    private final List<Linha> linhas = new ArrayList<>();
    private ByteArrayOutputStream aberta = new ByteArrayOutputStream();
    private boolean enorme;
    private long fim;

    private SeparadorDeLinhas(long inicio) {
        this.fim = inicio;
    }

    /** Uma linha sem a quebra. A enorme vem sem o conteúdo. */
    record Linha(byte[] conteudo, boolean enorme) {
    }

    static SeparadorDeLinhas le(FileChannel canal, long inicio) throws IOException {
        SeparadorDeLinhas separador = new SeparadorDeLinhas(inicio);
        ByteBuffer bloco = ByteBuffer.allocate(BLOCO);
        long lido = 0;
        while (!separador.cheio() && (lido < BYTES_POR_TRECHO || separador.linhas.isEmpty())) {
            int quantos = canal.read(bloco.clear(), inicio + lido);
            if (quantos < 0) {
                break;
            }
            separador.separa(bloco.array(), quantos, inicio + lido);
            lido += quantos;
        }
        return separador;
    }

    List<Linha> linhas() {
        return linhas;
    }

    /** A posição logo depois da última linha inteira. */
    long fim() {
        return fim;
    }

    private boolean cheio() {
        return linhas.size() >= LINHAS_POR_TRECHO;
    }

    private void separa(byte[] bloco, int quantos, long posicaoDoBloco) {
        int comeco = 0;
        for (int i = 0; i < quantos && !cheio(); i++) {
            if (bloco[i] == '\n') {
                acrescenta(bloco, comeco, i - comeco);
                fechaLinha();
                comeco = i + 1;
                fim = posicaoDoBloco + comeco;
            }
        }
        acrescenta(bloco, comeco, quantos - comeco);
    }

    private void acrescenta(byte[] bloco, int comeco, int quantos) {
        if (!enorme && aberta.size() + quantos > MAIOR_LINHA) {
            enorme = true;
            aberta = new ByteArrayOutputStream();
        }
        if (!enorme) {
            aberta.write(bloco, comeco, quantos);
        }
    }

    private void fechaLinha() {
        linhas.add(new Linha(aberta.toByteArray(), enorme));
        aberta.reset();
        enorme = false;
    }
}
