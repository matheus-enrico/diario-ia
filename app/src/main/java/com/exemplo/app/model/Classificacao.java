package com.exemplo.app.model;

import java.util.List;
import java.util.Set;

/**
 * O que um comando fez. Os sites vêm como posições no texto dele, para que o que o comando esconde também suma do nome.
 *
 * @param suspeitos o que pode virar aviso, sem repetição
 * @param saidaEscondida se o código de saída do comando não é o dos testes que ele rodou
 */
public record Classificacao(Set<Tipo> tipos, List<Faixa> sites, boolean saidaEscondida, List<Suspeito> suspeitos) {
}
