package com.exemplo.app.model;

import java.time.Instant;

/**
 * Os avisos de um tipo, num projeto e num período.
 *
 * @param unidades quantos caminhos ou arquivos
 * @param alvo o nome de um deles: só interessa quando há um só
 * @param falhou se nenhuma das ações deu certo
 */
public record AvisoContado(long projeto, Aviso aviso, int unidades, String alvo, Instant ultimo, boolean falhou) {
}
