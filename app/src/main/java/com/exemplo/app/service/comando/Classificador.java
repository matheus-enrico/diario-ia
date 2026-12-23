package com.exemplo.app.service.comando;

import com.exemplo.app.model.Classificacao;
import com.exemplo.app.model.Faixa;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.Tipo;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Diz o que um comando de terminal fez. Na dúvida, "outro comando": nunca adivinha. */
public final class Classificador {

    private Classificador() {
    }

    public static Classificacao classifica(TextoCru texto) {
        Separador separador = Separador.de(texto.valor());
        Set<Tipo> tipos = EnumSet.noneOf(Tipo.class);
        List<Faixa> sites = new ArrayList<>();
        boolean saidaEscondida = false;
        List<Comando> comandos = separador.comandos();
        for (int i = 0; i < comandos.size(); i++) {
            List<Palavra> palavras = Prefixos.tira(comandos.get(i).palavras());
            if (!palavras.isEmpty() && !palavras.getFirst().entreAspas()) {
                String programa = Prefixos.programa(palavras.getFirst());
                List<Palavra> argumentos = palavras.subList(1, palavras.size());
                Optional<Tipo> tipo = Tabela.tipo(programa, argumentos);
                tipo.ifPresent(tipos::add);
                saidaEscondida |= tipo.filter(Tipo.TESTOU::equals).isPresent() && separador.escondido(i);
                sites.addAll(Sites.acessados(programa, argumentos));
            }
        }
        if (tipos.isEmpty() && sites.isEmpty()) {
            tipos.add(Tipo.OUTRO);
        }
        return new Classificacao(tipos, sites, saidaEscondida);
    }
}
