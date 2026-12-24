package com.exemplo.app.model;

/**
 * O que o registro conta do fim de uma ação, que pode ser lido antes dela.
 *
 * @param testes sucesso ou falha, conforme o resumo de testes que a saída trouxe; nulo se não trouxe nenhum
 */
public record Retorno(Identificador acao, Resultado resultado, boolean criou, Resultado testes) {
}
