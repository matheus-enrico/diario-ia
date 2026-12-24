package com.exemplo.app.service.comando;

import com.exemplo.app.model.TextoMontado;
import com.exemplo.app.model.TextoMontado.Fonte;
import com.exemplo.app.service.comando.Comando.Separacao;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Em que pasta cada comando roda, seguindo os {@code cd} de antes dele. Um {@code cd} que talvez não aconteça, como dentro de um
 * "if", deixa a pasta desconhecida: nunca adivinha.
 */
final class Pastas {

    private static final Pattern CASA_DE_ALGUEM = Pattern.compile("/(?:home|Users)/[^/]++");
    private static final Pattern MUDA_A_CASA = Pattern.compile("HOME\\+?=.*+", Pattern.DOTALL);
    private static final Set<String> ANTES_DO_COMANDO = Set.of("then", "do", "else", "elif", "{", "!");
    private static final Set<String> ABREM_BLOCO = Set.of("if", "while", "until", "for", "case", "select");
    private static final Set<String> FECHAM_BLOCO = Set.of("fi", "done", "esac");
    private static final Set<String> DEFINEM = Set.of("export", "declare", "local", "readonly", "unset", "typeset");

    private final Deque<Estado> deFora = new ArrayDeque<>();
    private Estado estado;
    private int blocos;
    private boolean depoisDeBarraVertical;

    /**
     * As pastas são nulas quando não dá para saber.
     *
     * @param daLista a pasta no começo dos comandos ligados por "&&" e "||"
     * @param mudou se um cd desta lista já mudou a pasta
     * @param depoisDeOu se um "||" desta lista já passou: daqui em diante, o comando talvez não rode
     */
    private record Estado(Letras atual, Letras anterior, Letras casa, Letras daLista, boolean mudou, boolean depoisDeOu) {

        Estado em(Letras nova) {
            return new Estado(nova, atual, casa, daLista, true, depoisDeOu);
        }

        Estado novaLista() {
            return new Estado(atual, anterior, casa, atual, false, false);
        }
    }

    Pastas(TextoMontado.Fontes fontes) {
        String pasta = fontes.pasta().valor();
        Letras atual = Letras.de(Fonte.PASTA, pasta, 0).caminho(null).orElse(null);
        Matcher dono = CASA_DE_ALGUEM.matcher(pasta);
        Letras casa = dono.lookingAt() ? Letras.de(Fonte.PASTA, dono.group(), 0) : Letras.de(Fonte.CASA, fontes.casa().valor(), 0);
        estado = new Estado(atual, null, casa, atual, false, false);
    }

    /** Nula se não dá para saber. */
    Letras atual() {
        // Depois de "cd x ||", o comando só roda se o cd falhou.
        return estado.depoisDeOu() && estado.mudou() ? null : estado.atual();
    }

    Letras casa() {
        return estado.casa();
    }

    /** Chamado antes de olhar o comando. */
    void entra(Comando comando) {
        for (int i = 0; i < comando.abre(); i++) {
            deFora.push(estado);
            estado = estado.novaLista();
        }
        int palavra = 0;
        while (palavra < comando.palavras().size()) {
            String texto = comando.palavras().get(palavra).texto();
            if (ABREM_BLOCO.contains(texto)) {
                blocos++;
            } else if (!ANTES_DO_COMANDO.contains(texto)) {
                break;
            }
            palavra++;
        }
        blocos = palavra == 0 && FECHAM_BLOCO.contains(comando.palavras().getFirst().texto()) ? Math.max(0, blocos - 1) : blocos;
    }

    /** Chamado depois de olhar o comando, com o programa dele e os argumentos. */
    void sai(Comando comando, String programa, List<Palavra> argumentos) {
        if (Set.of("cd", "pushd", "popd").contains(programa)) {
            cd(comando, programa, argumentos);
        }
        if (mudaACasa(programa.isEmpty() ? comando.palavras() : DEFINEM.contains(programa) ? argumentos : List.of())) {
            estado = new Estado(estado.atual(), estado.anterior(), null, estado.daLista(), estado.mudou(), estado.depoisDeOu());
        }
        for (int i = 0; i < comando.fim().fecha() && !deFora.isEmpty(); i++) {
            estado = deFora.pop();
        }
        separa(comando.fim().separacao());
    }

    private static boolean mudaACasa(List<Palavra> definidas) {
        return definidas.stream().map(Palavra::texto).anyMatch(texto -> "HOME".equals(texto) || MUDA_A_CASA.matcher(texto).matches());
    }

    private void separa(Separacao separacao) {
        depoisDeBarraVertical = separacao == Separacao.BARRA_VERTICAL;
        switch (separacao) {
            case LINHA -> estado = estado.novaLista();
            case OU -> estado = new Estado(estado.atual(), estado.anterior(), estado.casa(), estado.daLista(), estado.mudou(), true);
            // A lista inteira roda à parte: a pasta de quem vem depois é a de antes dela.
            case SEGUNDO_PLANO -> estado = new Estado(estado.daLista(), estado.anterior(), estado.casa(), estado.daLista(), false, false);
            default -> { }
        }
    }

    private void cd(Comando comando, String programa, List<Palavra> argumentos) {
        boolean encanado = depoisDeBarraVertical && comando.abre() == 0 || comando.fim().separacao() == Separacao.BARRA_VERTICAL;
        boolean emBloco = blocos > 0 || encanado && "{".equals(comando.palavras().getFirst().texto());
        if (emBloco || !encanado) {
            estado = estado.em(emBloco || estado.depoisDeOu() || "popd".equals(programa) ? null : destino(argumentos));
        }
    }

    private Letras destino(List<Palavra> argumentos) {
        List<Palavra> pastas = argumentos.stream().filter(palavra -> !palavra.opcao() || "-".equals(palavra.texto())).toList();
        if (pastas.isEmpty()) {
            return estado.casa();
        }
        if ("-".equals(pastas.getFirst().texto())) {
            return estado.anterior();
        }
        Expansao.Valor pasta = Expansao.de(pastas.getFirst(), this);
        return pasta.certo() ? pasta.letras().caminho(atual()).orElse(null) : null;
    }
}
