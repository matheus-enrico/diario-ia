package com.exemplo.app.controller.mcp;

import com.exemplo.app.controller.dto.Textos;
import com.exemplo.app.service.conversa.Conversa;
import com.exemplo.app.service.conversa.ConversaService;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
class AbrirConversa implements Ferramenta {

    private static final int DE_CADA_LADO = 5;
    private static final int MAIS_LETRAS = 2000;

    private final ConversaService conversas;
    private final RespostaMcp resposta;

    AbrirConversa(ConversaService conversas, RespostaMcp resposta) {
        this.conversas = conversas;
        this.resposta = resposta;
    }

    @Override
    public String nome() {
        return "abrir_conversa";
    }

    @Override
    public String titulo() {
        return "Abrir uma conversa antiga";
    }

    @Override
    public String descricao() {
        return "Mostra uma mensagem de uma conversa antiga do Claude Code, com as 5 anteriores e as 5 seguintes. Cada uma vem "
                + "com até 2.000 letras. Use a sessão e a mensagem de um trecho de buscar_conversas.";
    }

    @Override
    public List<Parametro> parametros() {
        return List.of(new Parametro("sessao", "O valor de Sessão de um trecho de buscar_conversas.", true),
                new Parametro("mensagem", "O valor de Mensagem do mesmo trecho.", true));
    }

    @Override
    public CallToolResult responde(Argumentos argumentos) {
        Conversa conversa = conversas.emVolta(argumentos.texto("sessao"), argumentos.texto("mensagem"), DE_CADA_LADO, DE_CADA_LADO)
                .orElseThrow(() -> new PedidoErrado("Não achei essa mensagem nessa sessão. Use os valores de Sessão e de Mensagem "
                        + "de um mesmo trecho de buscar_conversas."));
        List<Conversa.Item> itens = conversa.mensagens();
        int escolhida = IntStream.range(0, itens.size()).filter(i -> itens.get(i).escolhida()).findFirst().orElse(-1);
        String inicio = "Projeto: " + resposta.nome(conversa.projeto().nome())
                + (conversa.projeto().caminho() == null ? "" : " (" + resposta.nome(conversa.projeto().caminho()) + ")")
                + "\nHá mensagens antes destas: " + simOuNao(conversa.maisAntes())
                + "\nHá mensagens depois destas: " + simOuNao(conversa.maisDepois());
        return resposta.partes(inicio, itens.stream().map(AbrirConversa::parte).toList(), MAIS_LETRAS, escolhida);
    }

    private static String simOuNao(boolean ha) {
        return ha ? "sim. Para ver, abra a da ponta" : "não";
    }

    private static RespostaMcp.Parte parte(Conversa.Item item) {
        return new RespostaMcp.Parte((item.escolhida() ? "Mensagem escolhida: " : "Mensagem: ") + item.mensagem()
                + "\nData: " + Textos.quando(item.quando()) + "\nAutor: " + Textos.autor(item.autor()) + "\nTexto:", item.texto());
    }
}
