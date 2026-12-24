package com.exemplo.app.controller.dto;

/** O que a página de erro diz a quem usa. */
public record ErroResposta(String titulo, String explicacao) {

    public static final ErroResposta DATA_ERRADA = new ErroResposta("Data não entendida",
            "Escreva uma data que exista, com ano, mês e dia, assim: /?dia=2026-12-23.");
    public static final ErroResposta PROJETO_NAO_ENCONTRADO = new ErroResposta("Projeto não encontrado",
            "Este projeto não existe no diário.");
    public static final ErroResposta CONVERSA_NAO_ENCONTRADA = new ErroResposta("Conversa não encontrada",
            "Esta mensagem não existe no diário, ou é de outra conversa.");

    public static ErroResposta de(int codigo) {
        return switch (codigo) {
            case 403 -> new ErroResposta("Pedido recusado",
                    "O diário só atende este computador, no endereço localhost ou 127.0.0.1.");
            case 404 -> new ErroResposta("Página não encontrada", "Este endereço não existe no diário.");
            case 405 -> new ErroResposta("Pedido não aceito", "O diário só mostra páginas: nada aqui pode ser enviado.");
            default -> codigo < 500
                    ? new ErroResposta("Pedido não entendido", "O diário não entendeu este endereço.")
                    : new ErroResposta("Algo deu errado", "Tente de novo daqui a pouco. O log do programa diz o que falhou.");
        };
    }
}
