package com.exemplo.app.model;

import java.util.regex.Pattern;

/** O valor que ocupa linhas inteiras, em YAML: as linhas recuadas embaixo de um nome, ou o resto da linha de um item. */
final class Yaml {

    private static final Pattern BLOCO = Pattern.compile(
            "[ \\t]*+(?:[!&][\\w!./-]*+[ \\t]++){0,3}+[|>][+\\d-]{0,2}+(?=\\s|\\z)[ \\t]*+");
    /** Só com palavras, o comentário não tem como trazer outro segredo. */
    private static final Pattern COMENTARIO_COMUM = Pattern.compile("#[\\p{L} ]{0,200}+\\r?+(?:\\n|\\z)");
    private static final Pattern FIM_DA_LINHA = Pattern.compile("\\r?+(?:\\n|\\z)");
    private static final Pattern TRACOS = Pattern.compile("(?:-[ \\t]++)*+");

    private final Letras letras;
    private final Palavras palavras;

    Yaml(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
    }

    /** Se a palavra é a primeira de uma linha que começa com um traço. */
    boolean item(int inicio) {
        Aspa aspa = letras.aspaAntes(inicio);
        int traco = letras.espacosAntes(aspa == null ? inicio : aspa.inicio());
        int i = traco;
        while (letras.letra(i - 1) == '-' || letras.letra(i - 1) == ' ' || letras.letra(i - 1) == '\t') {
            i--;
        }
        return traco > i && letras.letra(traco - 1) == '-' && letras.letra(i - 1) == '\n' && letras.espaco(traco);
    }

    /** O resto da linha, sem as aspas em volta dele. */
    Faixa linha(int inicio, int limite) {
        int fim = Math.max(inicio, Math.min(letras.fimDaLinha(inicio), limite));
        while (fim > inicio && letras.espaco(fim - 1)) {
            fim--;
        }
        Aspa abre = letras.aspa(inicio);
        Aspa fecha = abre == null ? null : letras.aspaAntes(fim);
        boolean aspas = fecha != null && abre.fim() <= fecha.inicio() && abre.fechaCom(fecha);
        return aspas ? new Faixa(abre.fim(), fecha.inicio()) : new Faixa(inicio, fim);
    }

    /**
     * Marca todas as linhas mais recuadas do que a do nome, se o valor não começa na linha dele. Devolve onde elas terminam,
     * ou -1 se o valor não é assim.
     */
    int marca(int nome, int depoisDoSinal, int limite, AspasAbertas abertas, Marcas marcas) {
        int depoisDoBloco = letras.fim(BLOCO, depoisDoSinal);
        boolean bloco = depoisDoBloco >= 0;
        int comentario = bloco ? depoisDoBloco : espacos(depoisDoSinal);
        boolean comentado = letras.letra(comentario) == '#';
        if (!comentado && !letras.comeca(FIM_DA_LINHA, comentario)) {
            return -1;
        }
        int fim = Math.min(letras.fimDaLinha(comentario), limite);
        // Em "senha: #x", não dá para saber se é um comentário ou a senha.
        boolean comum = bloco && letras.comeca(COMENTARIO_COMUM, comentario);
        marcas.marca(comum ? new Faixa(comentario, comentario) : linha(comentario, limite));
        int fimDasLinhas = marcaRecuadas(nome, new Faixa(fim + 1, limite), bloco ? null : abertas, marcas);
        return fimDasLinhas < 0 && comentado ? fim : fimDasLinhas;
    }

    /** @param abertas nulo se as aspas das linhas são letras como as outras, como num bloco */
    private int marcaRecuadas(int nome, Faixa linhas, AspasAbertas abertas, Marcas marcas) {
        int comeco = letras.texto().lastIndexOf('\n', Math.max(0, nome - 1)) + 1;
        int recuo = espacos(comeco) - comeco;
        boolean dentroDeItem = letras.letra(comeco + recuo) == '-';
        int fim = -1;
        int linha = linhas.inicio();
        while (linha < linhas.fim()) {
            int texto = espacos(linha);
            boolean vazia = letras.espaco(texto);
            // Os itens de uma lista podem ficar no mesmo recuo do nome dela.
            boolean item = !dentroDeItem && texto - linha == recuo && letras.letra(texto) == '-' && letras.espaco(texto + 1);
            if (!vazia && texto - linha <= recuo && !item) {
                return fim;
            }
            if (!vazia) {
                Faixa valor = valor(letras.fim(TRACOS, texto), linhas.fim(), abertas);
                marcas.marca(valor);
                fim = Math.min(letras.fimDaLinha(Math.max(texto, valor.fim())), linhas.fim());
            }
            linha = letras.fimDaLinha(Math.max(texto, fim)) + 1;
        }
        return fim;
    }

    /** A linha toda ou, se ele está entre aspas que só fecham em outra, até elas. */
    private Faixa valor(int inicio, int limite, AspasAbertas abertas) {
        Aspa abre = abertas == null ? null : letras.aspa(inicio);
        Aspa fecha = abre == null ? null : palavras.fechamento(abre, abertas.ate(inicio));
        return fecha == null || letras.mesmaLinha(inicio, fecha.inicio())
                ? linha(inicio, limite)
                : palavras.ateFechar(abre.fim(), fecha, abertas);
    }

    private int espacos(int inicio) {
        int i = inicio;
        while (letras.letra(i) == ' ' || letras.letra(i) == '\t') {
            i++;
        }
        return i;
    }
}
