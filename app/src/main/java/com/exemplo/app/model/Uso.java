package com.exemplo.app.model;

import java.util.Optional;

/**
 * Uma ação da IA, como aparece no registro. O detalhe é o comando, o caminho, o site ou o nome da ferramenta. O tipo de um
 * comando de terminal só se sabe depois de lê-lo.
 *
 * @param pasta o cwd da linha, de onde partem os caminhos do comando
 * @param mudanca só dos arquivos em que ficam as {@link Dependencias}
 */
public record Uso(Identificador codigo, Tipo tipo, TextoCru detalhe, boolean comando, Optional<TextoCru> pasta,
        Optional<Mudanca> mudanca) {
}
