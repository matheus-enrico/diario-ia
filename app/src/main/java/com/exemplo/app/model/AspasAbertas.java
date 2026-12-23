package com.exemplo.app.model;

import java.util.ArrayList;
import java.util.List;

/**
 * As aspas que estão abertas num ponto do texto. Anda só para a frente e vê cada letra uma vez.
 *
 * <p>Sem isto não dá para saber se as aspas depois de {@code senha=x} abrem mais um pedaço da senha ou fecham o texto em
 * volta dela.
 */
final class AspasAbertas {

    static final int MAIS_FUNDO = 16;

    private final Letras letras;
    private final List<Aspa> abertas = new ArrayList<>();
    /** As abertas que ainda valem ali: {@code $(} esquece as aspas logo antes dele, mas não as de mais longe. */
    private final List<Aspa> emVolta = new ArrayList<>();
    private int posicao;

    AspasAbertas(Letras letras) {
        this.letras = letras;
    }

    AspasAbertas ate(int fim) {
        while (posicao < fim) {
            char letra = letras.letra(posicao);
            if (letra != '\\' && !Aspa.aspas(letra)) {
                mudaParenteses(letra);
                posicao++;
                continue;
            }
            Aspa aspa = letras.aspa(posicao);
            if (aspa == null) {
                int barras = letras.barras(posicao);
                posicao += barras + barras % 2;
            } else {
                muda(aspa);
                posicao = aspa.fim();
            }
        }
        return this;
    }

    /** Em {@code "$(echo "x y")"}, o terminal começa a contar as aspas de novo dentro dos parênteses. */
    private void mudaParenteses(char letra) {
        if (letra == ')' && noParentese()) {
            abertas.removeLast();
            refazEmVolta();
        } else if (letra == '(' && abertas.size() < MAIS_FUNDO && (noParentese() || abreComando())) {
            // Só o "$(" muda a conta. O nível 1 marca um parêntese comum dentro dele.
            abertas.add(new Aspa(posicao, posicao, '(', noParentese() && !abreComando() ? 1 : 0));
            refazEmVolta();
        }
    }

    private void refazEmVolta() {
        emVolta.clear();
        for (Aspa aspa : abertas) {
            if (aspa.tipo() != '(') {
                emVolta.add(aspa);
            } else if (aspa.nivel() == 0 && !emVolta.isEmpty()) {
                emVolta.removeLast();
            }
        }
    }

    private boolean abreComando() {
        return letras.letra(posicao - 1) == '$' && (abertas.isEmpty() || !abertas.getLast().barraComum());
    }

    /** Se o que abriu por último foi um {@code $(}, e não aspas. */
    boolean noParentese() {
        return !abertas.isEmpty() && abertas.getLast().tipo() == '(';
    }

    private void muda(Aspa aspa) {
        int par = par(aspa);
        if (par >= 0 && abertas.get(par).simples() && escapada(aspa)) {
            return;
        }
        if (par >= 0) {
            abertas.subList(par, abertas.size()).clear();
        } else if (abertas.size() < MAIS_FUNDO && abre(aspa)) {
            abertas.add(aspa);
        }
        refazEmVolta();
    }

    private int par(Aspa aspa) {
        int i = abertas.size() - 1;
        while (i >= 0 && !abertas.get(i).fechaCom(aspa)) {
            i = abertas.get(i).tipo() == '(' ? -1 : i - 1;
        }
        return i;
    }

    /** Em "d'água", "os users' " e 5", a letra antes mostra que não abrem nada. */
    private boolean abre(Aspa aspa) {
        if (aspa.nivel() > 0 && (aspa.tipo() == '\'' && nenhuma() || escapadaSozinha(aspa))) {
            return false;
        }
        if (!letras.letraOuNumero(aspa.inicio() - 1)) {
            return true;
        }
        return !apostrofo(aspa) && !letras.espaco(aspa.fim()) && ".,;:)]}!?".indexOf(letras.letra(aspa.fim())) < 0;
    }

    /** Fora de um texto entre aspas simples, {@code '\''} é outra coisa, como uma letra em Java. */
    private boolean escapadaSozinha(Aspa aspa) {
        return aspa.tipo() == Aspa.ESCAPADA && abertas.stream().noneMatch(Aspa::simples);
    }

    /** Em {@code -u'ana:x'} a letra é de uma opção, e as aspas abrem. */
    boolean apostrofo(Aspa aspa) {
        return (aspa.tipo() == '\'' || aspa.tipo() == Aspa.ESCAPADA)
                && letras.letraOuNumero(aspa.inicio() - 1) && letras.letraOuNumero(aspa.fim())
                && letras.letra(aspa.inicio() - 2) != '-';
    }

    /** O terminal não tem escape dentro de aspas simples, mas outras linguagens têm: {@code 'it\'s'}. */
    boolean escapada(Aspa aspa) {
        return barrasDeDentro(letras.barrasAntes(aspa.posicao())) % 2 == 1 && letras.letraOuNumero(aspa.fim())
                && letras.texto().indexOf('\'', aspa.fim()) >= 0;
    }

    boolean nenhuma() {
        return emVolta.isEmpty();
    }

    /**
     * Quantas destas barras o comando de dentro recebe. Cada texto entre aspas duplas em volta dele junta as barras de duas em
     * duas: {@code sh -c "echo a\\\\ b"} roda {@code echo a\\ b}.
     */
    int barrasDeDentro(int barras) {
        int restam = barras;
        for (Aspa aspa : emVolta) {
            restam = aspa.barraComum() ? restam : (restam + 1) / 2;
        }
        return restam;
    }

    int quantas() {
        return abertas.size();
    }

    /** As que abriram em cada profundidade, a partir de 0, a mais de fora. */
    Aspa aberta(int profundidade) {
        return abertas.get(profundidade);
    }

    /** Se as aspas são iguais a umas que já estavam abertas. */
    boolean fecha(Aspa aspa) {
        return par(aspa) >= 0;
    }

    /** Se fecham umas de fora e a palavra acaba ali. Em {@code "senha="$X}, o terminal junta o que vem grudado. */
    boolean encerra(Aspa aspa) {
        if (!fecha(aspa) || letras.letraOuNumero(aspa.fim()) || letras.letra(aspa.fim()) == '$') {
            return false;
        }
        Aspa seguinte = letras.aspa(aspa.fim());
        return seguinte == null || fecha(seguinte);
    }

    /** As aspas logo antes da posição, se são as últimas que abriram. Senão, nulo. */
    Aspa queAbremEm(int inicio) {
        Aspa antes = letras.aspaAntes(inicio);
        return antes != null && !abertas.isEmpty() && abertas.getLast().posicao() == antes.posicao() ? antes : null;
    }
}
