package com.exemplo.app.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Texto sem segredo, o único que o banco aceita. O construtor é fechado: não há como criar um sem passar pela {@link Mascara}. */
public final class TextoSeguro {

    private static final Pattern OCULTOS_COLADOS = Pattern.compile("(?:\\[OCULTO]){2,}+");

    private final String valor;

    private TextoSeguro(String valor) {
        this.valor = valor;
    }

    public static TextoSeguro de(TextoCru texto) {
        return new TextoSeguro(Mascara.esconde(texto.valor(), false));
    }

    /** Num caminho, a barra encerra o segredo: o que vem depois é o nome de outra pasta. */
    public static TextoSeguro deCaminho(TextoCru caminho) {
        return new TextoSeguro(Mascara.esconde(caminho.valor(), true));
    }

    /** O nome de um servidor, em minúsculas. A troca vem antes, porque há chaves que só se reconhecem pelas maiúsculas. */
    public static TextoSeguro deServidor(TextoCru servidor) {
        String seguro = Mascara.esconde(servidor.valor(), true);
        return new TextoSeguro(seguro.toLowerCase(Locale.ROOT).replace(Marcas.OCULTO.toLowerCase(Locale.ROOT), Marcas.OCULTO));
    }

    /** Os nomes de servidor que estão nestas posições de um comando. O que o comando esconde, eles escondem. */
    static List<TextoSeguro> deServidores(TextoCru comando, List<Faixa> servidores) {
        return servidores.isEmpty() ? List.of() : Mascara.esconde(comando.valor(), false, servidores).stream()
                .map(TextoCru::new).map(TextoSeguro::deServidor).toList();
    }

    /** Cada pedaço esconde o que a fonte dele esconde. O texto pronto passa pela troca de novo, porque juntar pode formar um segredo. */
    static List<TextoSeguro> deMontados(TextoMontado.Fontes fontes, List<TextoMontado> montados) {
        Map<TextoMontado.Fonte, Iterator<String>> pedacos = new EnumMap<>(TextoMontado.Fonte.class);
        for (TextoMontado.Fonte fonte : TextoMontado.Fonte.values()) {
            List<Faixa> faixas = montados.stream().flatMap(montado -> montado.recortes().stream())
                    .filter(recorte -> recorte.fonte() == fonte).map(TextoMontado.Recorte::faixa).toList();
            pedacos.put(fonte, faixas.isEmpty() ? List.<String>of().iterator()
                    : Mascara.esconde(fontes.de(fonte).valor(), fonte != TextoMontado.Fonte.ACAO, faixas).iterator());
        }
        List<TextoSeguro> seguros = new ArrayList<>();
        for (TextoMontado montado : montados) {
            StringBuilder junto = new StringBuilder();
            montado.recortes().forEach(recorte -> junto.append(pedacos.get(recorte.fonte()).next()));
            seguros.add(new TextoSeguro(OCULTOS_COLADOS.matcher(Mascara.esconde(junto.toString(), true)).replaceAll(Marcas.OCULTO)));
        }
        return seguros;
    }

    public String valor() {
        return valor;
    }
}
