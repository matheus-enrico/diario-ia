package com.exemplo.app.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** O valor que ocupa linhas inteiras, em YAML: as linhas recuadas embaixo de um nome, ou o resto da linha de um item. */
final class Yaml {

    private static final Pattern BLOCO = Pattern.compile(
            "[ \\t]*+(?:[!&][\\w!./-]*+[ \\t]++){0,3}+[|>][+\\d-]{0,2}+(?=\\s|\\z)[ \\t]*+");
    /** Só com palavras, o comentário não tem como trazer outro segredo. */
    private static final Pattern COMENTARIO_COMUM = Pattern.compile("#[\\p{L} ]{0,200}+\\r?+(?:\\n|\\z)");
    private static final Pattern FIM_DA_LINHA = Pattern.compile("\\r?+(?:\\n|\\z)");
    private static final Pattern TRACOS = Pattern.compile("(?:-[ \\t]++)*+");

    private static final Pattern ETIQUETA = Pattern.compile("(?:(?:!!|&)[\\w-]++[ \\t]++)++");
    private static final int MAIS_COMENTARIOS = 20;

    private final Letras letras;
    private final Palavras palavras;
    /** O fim da última linha que se viu não ter nada recuado embaixo. */
    private int semNadaEmbaixo = -1;

    Yaml(Letras letras, Palavras palavras) {
        this.letras = letras;
        this.palavras = palavras;
    }

    /** Pula {@code !!str} e {@code &nome}. Somem também, porque uma senha pode começar assim. */
    int depoisDaEtiqueta(int inicio, Marcas marcas) {
        int fim = letras.fim(ETIQUETA, inicio);
        if (fim < 0) {
            return inicio;
        }
        marcas.marca(linha(inicio, fim));
        return fim;
    }

    /** Se a palavra é a primeira de uma linha que começa com um traço. */
    boolean item(int inicio) {
        Aspa aspa = letras.aspaAntes(inicio);
        int traco = letras.espacosAntes(aspa == null ? inicio : aspa.inicio());
        int i = traco;
        while (letras.letra(i - 1) == '-' || letras.letra(i - 1) == ' ' || letras.letra(i - 1) == '\t') {
            i--;
        }
        boolean comecaLinha = letras.letra(i - 1) == '\n' || Aspa.aspas(letras.letra(i - 1));
        return comecaLinha && traco > i && letras.letra(traco - 1) == '-' && letras.espaco(traco);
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
        int fimDasLinhas = marcaEmbaixo(nome, new Faixa(fim, limite), bloco ? null : abertas, marcas);
        // Em "senha: #x", sem nada embaixo, o "#x" é a senha, e o que vem depois dela é outra coisa.
        boolean senha = fimDasLinhas < 0 && !bloco && !letras.espaco(comentario + 1);
        if (!comentado || senha) {
            return fimDasLinhas;
        }
        marcaComentario(comentario, bloco, limite, marcas);
        return Math.max(fim, fimDasLinhas);
    }

    private void marcaComentario(int comentario, boolean bloco, int limite, Marcas marcas) {
        if (!bloco || !letras.comeca(COMENTARIO_COMUM, comentario)) {
            marcas.marca(linha(comentario, limite));
        }
    }

    private int marcaEmbaixo(int nome, Faixa resto, AspasAbertas abertas, Marcas marcas) {
        int fimDaLinha = resto.inicio();
        if (fimDaLinha == resto.fim() || fimDaLinha == semNadaEmbaixo) {
            return -1;
        }
        int fim = marcaRecuadas(nome, new Faixa(fimDaLinha + 1, resto.fim()), abertas, marcas);
        semNadaEmbaixo = fim < 0 ? fimDaLinha : semNadaEmbaixo;
        return fim;
    }

    /** @param abertas nulo se as aspas das linhas são letras como as outras, como num bloco */
    private int marcaRecuadas(int nome, Faixa linhas, AspasAbertas abertas, Marcas marcas) {
        int comeco = letras.comecoDaLinha(nome);
        int recuo = espacos(comeco) - comeco;
        List<Faixa> comentarios = new ArrayList<>();
        int fim = -1;
        int linha = linhas.inicio();
        while (linha < linhas.fim() && comentarios.size() < MAIS_COMENTARIOS) {
            int texto = espacos(linha);
            if (embaixo(linha, texto, comeco + recuo, recuo)) {
                comentarios.forEach(marcas::marca);
                comentarios.clear();
                Faixa valor = valor(letras.fim(TRACOS, texto), linhas.fim(), abertas);
                marcas.marca(valor);
                fim = Math.min(letras.fimDaLinha(Math.max(texto, valor.fim())), linhas.fim());
            } else if (letras.letra(texto) == '#') {
                // Um comentário não acaba com as linhas do valor, mesmo sem recuo. Some se elas continuarem depois dele.
                comentarios.add(linha(texto, linhas.fim()));
            } else if (!letras.espaco(texto)) {
                return fim;
            }
            linha = letras.fimDaLinha(Math.max(texto, fim)) + 1;
        }
        return fim;
    }

    /** Se a linha é do valor: tem recuo maior do que a do nome ou, numa lista, um traço no mesmo recuo dele. */
    private boolean embaixo(int linha, int texto, int comecoDoNome, int recuo) {
        if (letras.espaco(texto)) {
            return false;
        }
        boolean item = letras.letra(texto) == '-' && letras.espaco(texto + 1) && letras.letra(comecoDoNome) != '-';
        return texto - linha > recuo || item && texto - linha == recuo;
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
