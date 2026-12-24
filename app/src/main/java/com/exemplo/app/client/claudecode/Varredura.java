package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Erro;
import com.exemplo.app.model.ProblemaDaPasta;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Junta os arquivos .jsonl de verdade. Atalho e fila ficam de fora, e o que não abre não impede o resto. */
class Varredura extends SimpleFileVisitor<Path> {

    private static final Logger LOG = LoggerFactory.getLogger(Varredura.class);

    private final List<Registro> registros = new ArrayList<>();
    private boolean faltouPermissao;

    @Override
    public FileVisitResult visitFile(Path arquivo, BasicFileAttributes atributos) {
        if (atributos.isRegularFile() && arquivo.getFileName().toString().endsWith(".jsonl")) {
            registros.add(new Registro(arquivo, atributos.lastModifiedTime()));
        }
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFileFailed(Path arquivo, IOException erro) {
        return segue(erro);
    }

    @Override
    public FileVisitResult postVisitDirectory(Path pasta, IOException erro) {
        return erro == null ? FileVisitResult.CONTINUE : segue(erro);
    }

    private FileVisitResult segue(IOException erro) {
        faltouPermissao |= erro instanceof AccessDeniedException;
        LOG.warn("Não consegui olhar um item da pasta de registros: {}", Erro.resumo(erro));
        return FileVisitResult.CONTINUE;
    }

    /** Do mais antigo para o mais novo. */
    Achados achados() {
        if (registros.isEmpty()) {
            return Achados.nenhum(faltouPermissao ? ProblemaDaPasta.SEM_PERMISSAO : ProblemaDaPasta.VAZIA);
        }
        registros.sort(Comparator.comparing(Registro::alteracao).thenComparing(Registro::caminho));
        return new Achados(registros, Optional.empty());
    }
}
