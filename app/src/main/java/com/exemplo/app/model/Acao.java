package com.exemplo.app.model;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Uma ação pronta para guardar, com tudo o que ela fez. */
public record Acao(Identificador codigo, TextoSeguro detalhe, List<Efeito> efeitos, boolean saidaEscondida,
        List<Suspeita> suspeitas) {

    public static Acao de(Uso uso) {
        TextoCru detalhe = uso.detalhe();
        return switch (uso.tipo()) {
            case OUTRO -> de(uso, TextoSeguro.de(detalhe), Efeito.semAlvo(uso.tipo()));
            case ACESSOU_SITE -> {
                TextoSeguro servidor = TextoSeguro.deServidor(detalhe);
                yield de(uso, servidor, Efeito.site(detalhe.valor(), servidor));
            }
            // A chave sai do valor cru: com segredos trocados, dois arquivos diferentes pareceriam um só.
            default -> {
                TextoSeguro caminho = TextoSeguro.deCaminho(detalhe);
                yield de(uso, caminho, new Efeito(uso.tipo(), Chave.de(detalhe), caminho));
            }
        };
    }

    private static Acao de(Uso uso, TextoSeguro detalhe, Efeito efeito) {
        return new Acao(uso.codigo(), detalhe, List.of(efeito), false, suspeitas(uso, detalhe, efeito));
    }

    private static List<Suspeita> suspeitas(Uso uso, TextoSeguro detalhe, Efeito efeito) {
        String caminho = uso.detalhe().valor();
        if (uso.tipo() == Tipo.LEU && ArquivoDeSenhas.parece(caminho)) {
            return List.of(new Suspeita(Aviso.SENHAS, efeito.chave(), detalhe, List.of(), false));
        }
        if (uso.mudanca().isEmpty()) {
            return List.of();
        }
        // Quem grava por cima não diz o que havia antes: só se sabe que a dependência é nova se o arquivo também é.
        return Suspeita.de(new TextoMontado.Fontes(uso.mudanca().get().depois(), new TextoCru(""), new TextoCru("")),
                Dependencias.acrescentadas(caminho, uso.mudanca().get()).stream().map(nome -> new Suspeito(Aviso.INSTALOU, nome)).toList(),
                uso.tipo() == Tipo.ESCREVEU);
    }

    /** @param fontes os textos de onde saíram os alvos dos suspeitos */
    public static Acao de(Uso uso, Classificacao classificacao, TextoMontado.Fontes fontes) {
        String comando = uso.detalhe().valor();
        // O mesmo site duas vezes no comando é um acesso só.
        Map<String, Faixa> sites = new LinkedHashMap<>();
        classificacao.sites().forEach(site ->
                sites.putIfAbsent(comando.substring(site.inicio(), site.fim()).toLowerCase(Locale.ROOT), site));
        Iterator<TextoSeguro> alvos = TextoSeguro.deServidores(uso.detalhe(), List.copyOf(sites.values())).iterator();
        Stream<Efeito> efeitos = Stream.concat(classificacao.tipos().stream().map(Efeito::semAlvo),
                sites.keySet().stream().map(site -> Efeito.site(site, alvos.next())));
        return new Acao(uso.codigo(), TextoSeguro.de(uso.detalhe()), efeitos.toList(), classificacao.saidaEscondida(),
                Suspeita.de(fontes, classificacao.suspeitos(), false));
    }
}
