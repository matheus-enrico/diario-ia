package com.exemplo.app.model;

import java.time.Instant;

/**
 * Os avisos de um tipo, num projeto e num período.
 *
 * @param unidades quantos caminhos, pacotes, arquivos ou sessões
 * @param alvo o nome de um deles: só interessa quando há um só, e é vazio nas sessões
 * @param falhou se nenhuma das ações deu certo
 */
public record AvisoContado(long projeto, Aviso aviso, int unidades, String alvo, Instant ultimo, boolean falhou) {
}
