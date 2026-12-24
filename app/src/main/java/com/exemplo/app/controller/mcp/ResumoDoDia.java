package com.exemplo.app.controller.mcp;

import static java.util.stream.Collectors.joining;

import com.exemplo.app.controller.dto.DiaResposta;
import com.exemplo.app.controller.dto.LeituraResposta;
import com.exemplo.app.service.diario.DiarioService;
import com.exemplo.app.service.leitura.Rodada;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Order(3)
class ResumoDoDia implements Ferramenta {

    private static final String DATA_ERRADA = "A data não foi entendida. Escreva uma data que exista, com ano, mês e dia, assim: "
            + "2026-12-23.";

    private final DiarioService diario;
    private final Rodada rodada;
    private final Environment ambiente;
    private final RespostaMcp resposta;

    ResumoDoDia(DiarioService diario, Rodada rodada, Environment ambiente, RespostaMcp resposta) {
        this.diario = diario;
        this.rodada = rodada;
        this.ambiente = ambiente;
        this.resposta = resposta;
    }

    @Override
    public String nome() {
        return "resumo_do_dia";
    }

    @Override
    public String titulo() {
        return "Resumo de um dia";
    }

    @Override
    public String descricao() {
        return "Diz o que a IA fez num dia, em cada projeto, e o que merece atenção, como arquivos apagados fora do projeto. São as "
                + "mesmas frases da página do diário.";
    }

    @Override
    public List<Parametro> parametros() {
        return List.of(new Parametro("data", "O dia, como 2026-12-23.", true));
    }

    @Override
    public CallToolResult responde(Argumentos argumentos) {
        LocalDate data = argumentos.data("data", DATA_ERRADA);
        if (data == null) {
            throw new PedidoErrado(DATA_ERRADA);
        }
        LeituraResposta leitura = LeituraResposta.de(rodada.situacao());
        DiaResposta dia = DiaResposta.de(diario.dia(data), diario.hoje(), leitura.frase() != null);
        // A porta de verdade, que só existe depois de o servidor subir.
        return resposta.linhas(linhas(dia, leitura), "Veja o dia inteiro em http://localhost:"
                + ambiente.getProperty("local.server.port") + "/?dia=" + data);
    }

    /** Na ordem da página: os avisos primeiro. */
    private List<String> linhas(DiaResposta dia, LeituraResposta leitura) {
        List<String> linhas = new ArrayList<>(List.of("Resumo de " + dia.titulo().porExtenso()));
        if (leitura.frase() != null) {
            linhas.add(leitura.frase());
        }
        if (!dia.avisos().isEmpty()) {
            linhas.add("Merece atenção:");
            dia.avisos().forEach(aviso -> linhas.add("- " + resposta.nome(aviso.nome()) + ": " + aviso.oQueHouve()));
        }
        if (dia.explicacao() != null) {
            linhas.add(dia.explicacao());
        }
        if (dia.ultimo() != null) {
            linhas.add("O último dia com ações é " + dia.ultimo().data() + ", " + dia.ultimo().titulo() + ".");
        }
        for (DiaResposta.Bloco projeto : dia.projetos()) {
            linhas.add("Projeto " + resposta.nome(projeto.caminho() == null ? projeto.nome()
                    : projeto.nome() + " (" + projeto.caminho() + ")") + ":");
            projeto.linhas().forEach(linha -> linhas.add("- " + linha.frase()));
            if (!projeto.mais().isEmpty()) {
                linhas.add("- E mais: " + projeto.mais().stream().map(DiaResposta.Linha::frase).collect(joining(", ")));
            }
            if (projeto.foraDaContagem()) {
                linhas.add("- Há ações fora da contagem, que a página mostra.");
            }
        }
        return linhas;
    }
}
