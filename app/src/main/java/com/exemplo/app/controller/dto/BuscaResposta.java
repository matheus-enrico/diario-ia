package com.exemplo.app.controller.dto;

import com.exemplo.app.service.conversa.Busca;
import com.exemplo.app.service.diario.NomeDoProjeto;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** A página da busca. Sem erro, ele vem nulo; sem busca feita, os resultados. */
public record BuscaResposta(BuscaPedido pedido, List<Projeto> projetos, Erro erro, Resultados resultados) {

    public record Projeto(String codigo, String nome, boolean escolhido) {
    }

    /**
     * @param campo o que corrigir: texto, de ou ate
     * @param dataTorta se há uma data que um campo de data não conseguiria mostrar
     */
    public record Erro(String campo, String frase, boolean dataTorta) {

        private static final String COMO_ESCREVER =
                " não foi entendida. Escreva uma data que exista, com ano, mês e dia, assim: 2026-12-23.";
        public static final Erro INICIAL_ERRADA = new Erro("de", "A data inicial" + COMO_ESCREVER, true);
        public static final Erro FINAL_ERRADA = new Erro("ate", "A data final" + COMO_ESCREVER, true);

        public static Erro de(Busca.Problema problema) {
            return switch (problema) {
                case SEM_PALAVRA -> new Erro("texto", "Escreva pelo menos uma palavra para buscar.", false);
                case TEXTO_LONGO -> new Erro("texto", "O texto passa de 200 letras, que é o limite. Use menos palavras.", false);
                case DATAS_TROCADAS -> new Erro("ate", "A data final vem antes da inicial. Corrija uma das duas.", false);
            };
        }
    }

    /** Os endereços das páginas vizinhas vêm nulos quando não há. */
    public record Resultados(String quantidade, List<Item> itens, int pagina, int paginas, String anterior, String seguinte) {
    }

    public record Item(String projeto, String caminho, String autor, LocalDateTime momento, String quando,
            List<Busca.Pedaco> trecho, String conversa) {
    }

    public static BuscaResposta de(BuscaPedido pedido, Map<Long, NomeDoProjeto> projetos, Erro erro, Resultados resultados) {
        return new BuscaResposta(pedido, projetos.entrySet().stream().map(projeto -> {
            String codigo = projeto.getKey().toString();
            NomeDoProjeto nome = projeto.getValue();
            return new Projeto(codigo, nome.caminho() == null ? nome.nome() : nome.nome() + " (" + nome.caminho() + ")",
                    codigo.equals(pedido.projeto()));
        }).toList(), erro, resultados);
    }

    public static Resultados resultados(BuscaPedido pedido, int pagina, Busca.Achadas achadas) {
        return new Resultados(quantidade(achadas.total()), achadas.itens().stream().map(item -> item(item, pedido)).toList(), pagina,
                achadas.paginas(), pagina > 1 ? pedido.naPagina(pagina - 1) : null,
                pagina < achadas.paginas() ? pedido.naPagina(pagina + 1) : null);
    }

    private static Item item(Busca.Item item, BuscaPedido pedido) {
        return new Item(item.projeto().nome(), item.projeto().caminho(), Textos.autor(item.autor()), item.quando(),
                Textos.quando(item.quando()), item.trecho(),
                pedido.conversa(ConversaPedido.em(item.sessao(), item.mensagem()), item.mensagem()));
    }

    private static String quantidade(int total) {
        return switch (total) {
            case 0 -> "Nenhuma mensagem encontrada. Tente menos palavras ou outro período.";
            case 1 -> "1 mensagem encontrada";
            default -> total + " mensagens encontradas";
        };
    }
}
