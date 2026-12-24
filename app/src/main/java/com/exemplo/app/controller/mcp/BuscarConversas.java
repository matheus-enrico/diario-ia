package com.exemplo.app.controller.mcp;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.controller.dto.BuscaResposta;
import com.exemplo.app.controller.dto.Textos;
import com.exemplo.app.service.conversa.Busca;
import com.exemplo.app.service.conversa.BuscaService;
import com.exemplo.app.service.diario.NomeDoProjeto;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
class BuscarConversas implements Ferramenta {

    private static final int MAIS_TRECHOS = 10;
    private static final int MAIS_LETRAS = 300;

    private final BuscaService busca;
    private final RespostaMcp resposta;

    BuscarConversas(BuscaService busca, RespostaMcp resposta) {
        this.busca = busca;
        this.resposta = resposta;
    }

    @Override
    public String nome() {
        return "buscar_conversas";
    }

    @Override
    public String titulo() {
        return "Buscar conversas antigas";
    }

    @Override
    public String descricao() {
        return "Acha mensagens de conversas antigas do Claude Code que têm todas as palavras dadas. Devolve até 10 trechos, "
                + "com data, projeto, autor, sessão e mensagem. Para ler a conversa em volta de um trecho, passe a sessão e "
                + "a mensagem dele a abrir_conversa.";
    }

    @Override
    public List<Parametro> parametros() {
        return List.of(new Parametro("palavras", "Palavras inteiras, até 200 letras. Acento e maiúscula não importam.", true),
                new Parametro("projeto", "Só deste projeto: o nome dele, como aparece nos trechos, ou o caminho da pasta.", false),
                new Parametro("inicio", "Só deste dia em diante, como 2026-12-23.", false),
                new Parametro("fim", "Só até este dia, como 2026-12-23.", false));
    }

    @Override
    public CallToolResult responde(Argumentos argumentos) {
        Busca.Pedido pedido = new Busca.Pedido(argumentos.texto("palavras"), projeto(argumentos.texto("projeto")),
                argumentos.data("inicio", BuscaResposta.Erro.INICIAL_ERRADA.frase()),
                argumentos.data("fim", BuscaResposta.Erro.FINAL_ERRADA.frase()), 1);
        return switch (busca.busca(pedido)) {
            case Busca.Recusada(Busca.Problema problema) -> throw new PedidoErrado(BuscaResposta.Erro.de(problema).frase());
            case Busca.Achadas achadas -> {
                List<Busca.Item> itens = achadas.itens().stream().limit(MAIS_TRECHOS).toList();
                String inicio = BuscaResposta.quantidade(achadas.total())
                        + (achadas.total() > itens.size() ? ". Aqui estão as " + itens.size() + " mais parecidas" : "");
                yield resposta.partes(inicio, itens.stream().map(this::parte).toList(), MAIS_LETRAS, -1);
            }
        };
    }

    /** Nulo para todos. */
    private Long projeto(String nome) {
        if (nome.isEmpty()) {
            return null;
        }
        List<Long> achados = busca.projetosChamados(nome);
        if (achados.isEmpty()) {
            throw new PedidoErrado("Não há projeto com esse nome no diário. Use o nome como aparece nos trechos de uma busca sem "
                    + "projeto, ou o caminho completo da pasta.");
        }
        if (achados.size() > 1) {
            throw new PedidoErrado("Há mais de um projeto com esse nome. Use o caminho completo da pasta, que aparece nos "
                    + "trechos de uma busca sem projeto.");
        }
        return achados.getFirst();
    }

    private RespostaMcp.Parte parte(Busca.Item item) {
        NomeDoProjeto projeto = item.projeto();
        return new RespostaMcp.Parte("Data: " + Textos.quando(item.quando()) + "\nProjeto: " + resposta.nome(projeto.nome())
                + (projeto.caminho() == null ? "" : " (" + resposta.nome(projeto.caminho()) + ")")
                + "\nAutor: " + Textos.autor(item.autor()) + "\nSessão: " + item.sessao() + "\nMensagem: " + item.mensagem()
                + "\nTrecho:", item.trecho().stream().map(Busca.Pedaco::texto).collect(joining()));
    }
}
