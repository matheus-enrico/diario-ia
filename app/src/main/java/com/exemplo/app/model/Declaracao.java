package com.exemplo.app.model;

import java.util.regex.Pattern;

/**
 * Diz se o que vem em volta do sinal deixa dúvida de onde está o valor: em {@code token: string = "x"} e {@code token = a || "x"},
 * o segredo não é o que vem logo depois do sinal. Não entende linguagem nenhuma: na dúvida, some o texto inteiro.
 */
final class Declaracao {

    private static final String LITERAL = "[\"'`]";
    /** Um valor, que não seja só aspas vazias. */
    private static final String TEM_VALOR = "\\s*+(?!(" + LITERAL + ")\\1(?!\\1))\\S";
    /** Entre o nome e o "=" há um tipo, {@code token *string =}, ou o que se pode fazer com ele, {@code Token { get; set; } =}. */
    private static final Pattern TIPO_SEM_SINAL = Pattern.compile("(?:[ \\t]++[\\w.*&<>?\\[\\]]{1,100}+[ \\t]++"
            + "|[ \\t]*+\\{[^{}=\\n]{0,100}+}[ \\t]*+)=(?![=~>])" + TEM_VALOR);
    /** {@code token, nome = "x", "y"}: os nomes vêm juntos, e os valores, depois. */
    private static final Pattern VARIOS_NOMES = Pattern.compile("(?:[ \\t]*+,[ \\t]*+\\w{1,60}+){0,20}+\\)?+[ \\t]*+:?+=[ \\t]*+\\(?+"
            + LITERAL + "[^\"'`\\n]{1,200}+" + LITERAL + "[ \\t]*+,[ \\t]*+" + LITERAL);
    /** O nome é ele mesmo um valor, e o segredo está no campo ao lado: {@code name: TOKEN} e, embaixo, {@code value: x}. */
    private static final Pattern VALOR_AO_LADO = Pattern.compile("(?:" + LITERAL + "?+[\\s,]{1,60}+" + LITERAL + "?+|" + LITERAL
            + "[ \\t]*+\\{[^{}]{0,400}?\\b)(?:value|default)" + LITERAL + "?+[ \\t]*+[:=]" + TEM_VALOR);
    /** Depois do primeiro valor vem outro, que pode ser o segredo. */
    private static final Pattern OUTRO_VALOR = Pattern.compile(LITERAL + "?+\\s*+(?:(?:\\|\\||\\+|or\\b)\\s*+" + LITERAL
            + "|(?<=\\s)\\?[\\s?:]|if\\s[^\\n]{0,200}?\\selse\\s)");
    private static final Pattern MAIS_UM = Pattern.compile(LITERAL + "?+[ \\t]*+,[ \\t]*+" + LITERAL);

    private final Valor valor;
    private int semAtribuicaoAte;

    Declaracao(Valor valor) {
        this.valor = valor;
    }

    /** Depois do nome não vem ":" nem "=", mas há um mais adiante que é dele. */
    boolean semSinal(int fimDoNome) {
        return valor.comeca(TIPO_SEM_SINAL, fimDoNome) || valor.comeca(VARIOS_NOMES, fimDoNome) || valor.comeca(VALOR_AO_LADO, fimDoNome);
    }

    /** O que vem depois do valor mostra que ele era o tipo, ou só o primeiro de vários. */
    boolean continua(int sinal, Faixa lido) {
        if (lido.vazia() || lido.equals(Faixa.TUDO)) {
            return false;
        }
        return valor.comeca(OUTRO_VALOR, lido.fim())
                || (valor.letra(sinal - 1) == ':' ? atribui(lido.fim()) : valor.comeca(MAIS_UM, lido.fim()));
    }

    /**
     * Se há um "=" de atribuição dali até o fim da linha ou até outras aspas. Colado, como em {@code X=1}, é do terminal, a não
     * ser em {@code string | null="x"}. O que já foi visto sem achar não é visto de novo.
     */
    private boolean atribui(int fimDoValor) {
        int i = Aspas.aspas(valor.letra(fimDoValor)) ? fimDoValor + 1 : fimDoValor;
        if (i < semAtribuicaoAte) {
            return false;
        }
        boolean uniao = false;
        while (valor.letra(i) != '\n' && !Aspas.aspas(valor.letra(i))) {
            uniao |= valor.letra(i) == '|' || valor.letra(i) == '&';
            if (valor.letra(i) == '=' && atribuicao(i, uniao)) {
                return true;
            }
            i++;
        }
        semAtribuicaoAte = i;
        return false;
    }

    private boolean atribuicao(int igual, boolean uniao) {
        char depois = valor.letra(igual + 1);
        return depois != '=' && depois != '~'
                && (" \t])}?".indexOf(valor.letra(igual - 1)) >= 0 || uniao && Aspas.aspas(depois));
    }
}
