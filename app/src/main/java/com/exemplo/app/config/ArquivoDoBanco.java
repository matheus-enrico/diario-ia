package com.exemplo.app.config;

import com.exemplo.app.model.Erro;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** O lugar do banco no disco: só o dono abre, e um programa por vez. */
final class ArquivoDoBanco implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ArquivoDoBanco.class);
    private static final Set<PosixFilePermission> ARQUIVO_DO_DONO = PosixFilePermissions.fromString("rw-------");
    private static final Set<PosixFilePermission> PASTA_DO_DONO = PosixFilePermissions.fromString("rwx------");

    private final Path caminho;

    /** Fica num campo porque, sem referência, o coletor de lixo solta a trava e a segunda cópia entra. */
    private final FileLock trava;

    private ArquivoDoBanco(Path caminho, FileLock trava) {
        this.caminho = caminho;
        this.trava = trava;
    }

    static ArquivoDoBanco reserva(Path pedido) {
        try {
            Path caminho = caminhoReal(pedido.toAbsolutePath());
            Path arquivoDaTrava = irmao(caminho, ".trava");
            confereArquivoComum(caminho);
            confereArquivoComum(arquivoDaTrava);
            confereDono(caminho);
            FileLock trava = trava(arquivoDaTrava);
            if (trava == null) {
                throw new FalhaDeInicio("Outra cópia do programa já está usando o banco " + pedido
                        + ". Feche a outra ou escolha outro arquivo em SQLITE_ARQUIVO.");
            }
            return prepara(new ArquivoDoBanco(caminho, trava), arquivoDaTrava);
        } catch (IOException e) {
            throw naoAbre(pedido, e);
        }
    }

    /** Com a trava já na mão: qualquer falha daqui em diante a solta, para uma nova tentativa não esbarrar nela. */
    private static ArquivoDoBanco prepara(ArquivoDoBanco reservado, Path arquivoDaTrava) throws IOException {
        boolean pronto = false;
        try {
            Path caminho = reservado.caminho;
            criaSoDoDono(caminho);
            List.of(caminho, irmao(caminho, "-wal"), irmao(caminho, "-shm"), arquivoDaTrava)
                    .forEach(ArquivoDoBanco::fechaParaOsOutros);
            pronto = true;
            return reservado;
        } finally {
            if (!pronto) {
                reservado.close();
            }
        }
    }

    static FalhaDeInicio naoAbre(Path pedido, Exception causa) {
        return new FalhaDeInicio("Não consegui abrir o banco " + pedido + ". Confira se ele é um banco do diário e se você"
                + " pode escrever nele e na pasta dele, ou escolha outro arquivo em SQLITE_ARQUIVO.", causa);
    }

    /** Sem atalhos: por dois nomes diferentes, o mesmo banco tem a mesma trava. */
    private static Path caminhoReal(Path pedido) throws IOException {
        if (Files.isDirectory(pedido) || pedido.getParent() == null) {
            throw new FileSystemException("é uma pasta");
        }
        // A permissão só vale para as pastas criadas aqui: a que já existia pode ser de mais gente.
        Files.createDirectories(pedido.getParent(), PosixFilePermissions.asFileAttribute(PASTA_DO_DONO));
        return Files.exists(pedido, LinkOption.NOFOLLOW_LINKS)
                ? pedido.toRealPath()
                : pedido.getParent().toRealPath().resolve(pedido.getFileName());
    }

    /** Antes de abrir: abrir uma fila esperaria para sempre alguém do outro lado. */
    private static void confereArquivoComum(Path arquivo) throws IOException {
        if (Files.exists(arquivo, LinkOption.NOFOLLOW_LINKS) && !atributos(arquivo).isRegularFile()) {
            throw new FalhaDeInicio(arquivo + " não é um arquivo comum, e o programa precisa que seja. Confira o que ele é"
                    + " e tire-o dali, ou escolha outro arquivo em SQLITE_ARQUIVO.");
        }
    }

    /** O diário não pode ser gravado onde outra pessoa lê, e só o dono do arquivo consegue fechá-lo. */
    private static void confereDono(Path banco) throws IOException {
        if (Files.exists(banco, LinkOption.NOFOLLOW_LINKS) && deOutraPessoa(atributos(banco))
                && !PASTA_DO_DONO.containsAll(atributos(banco).permissions())) {
            throw new FalhaDeInicio("O banco " + banco + " é de outra pessoa, e outras pessoas deste computador podem"
                    + " abrir o que for gravado nele. Para usar um banco só seu, escolha outro arquivo em SQLITE_ARQUIVO.");
        }
    }

    private static PosixFileAttributes atributos(Path arquivo) throws IOException {
        return Files.readAttributes(arquivo, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean deOutraPessoa(PosixFileAttributes arquivo) {
        return !arquivo.owner().getName().equals(System.getProperty("user.name"));
    }

    private static Path irmao(Path caminho, String fim) {
        return caminho.resolveSibling(caminho.getFileName() + fim);
    }

    private static FileLock trava(Path arquivo) throws IOException {
        criaSoDoDono(arquivo);
        return travaOuFecha(FileChannel.open(arquivo, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS));
    }

    /** Nulo quando outra cópia já tem a trava. */
    private static FileLock travaOuFecha(FileChannel canal) throws IOException {
        FileLock trava = null;
        try {
            trava = canal.tryLock();
        } catch (OverlappingFileLockException e) {
            LOG.debug("O banco já está aberto neste mesmo processo.");
        } finally {
            if (trava == null) {
                canal.close();
            }
        }
        return trava;
    }

    private static void criaSoDoDono(Path arquivo) throws IOException {
        try {
            Files.createFile(arquivo, PosixFilePermissions.asFileAttribute(ARQUIVO_DO_DONO));
        } catch (FileAlreadyExistsException e) {
            LOG.debug("O arquivo {} já existia.", arquivo);
        }
    }

    /**
     * Para o arquivo que já existia: a versão anterior do programa deixava os outros lerem. Num atalho, não mexe: ele pode
     * apontar para um arquivo que não é do diário.
     */
    static void fechaParaOsOutros(Path arquivo) {
        try {
            if (!Files.exists(arquivo, LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            PosixFileAttributes atual = atributos(arquivo);
            // Conferido aqui porque a mudança de permissão do Java segue o atalho até quando se pede que não.
            if (atual.isSymbolicLink()) {
                throw new FileSystemException("é um atalho");
            }
            if (ARQUIVO_DO_DONO.containsAll(atual.permissions())) {
                return;
            }
            // O root conseguiria mudar o arquivo de outra pessoa, e ela ficaria sem ele.
            if (deOutraPessoa(atual)) {
                throw new FileSystemException("é de outra pessoa");
            }
            Files.setPosixFilePermissions(arquivo, ARQUIVO_DO_DONO);
        } catch (IOException e) {
            LOG.warn("Outras pessoas deste computador podem abrir o arquivo {}, e não consegui mudar a permissão dele."
                    + " Peça ao dono para rodar: chmod 600. {}", arquivo, Erro.resumo(e));
        }
    }

    Path caminho() {
        return caminho;
    }

    @Override
    public void close() throws IOException {
        trava.acquiredBy().close();
    }
}
