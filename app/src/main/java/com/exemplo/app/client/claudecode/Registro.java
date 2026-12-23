package com.exemplo.app.client.claudecode;

import com.exemplo.app.model.Chave;
import com.exemplo.app.model.TextoCru;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

/** Um arquivo .jsonl que o Claude Code gravou. */
public record Registro(Path caminho, FileTime alteracao) {

    public Chave chave() {
        return Chave.de(new TextoCru(caminho.toString()));
    }

    /** O nome para o log, sem letra que possa imitar outra linha dele. */
    public String nome() {
        return caminho.getFileName().toString().replaceAll("[^\\w.-]", "_");
    }
}
