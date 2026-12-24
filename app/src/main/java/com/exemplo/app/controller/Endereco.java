package com.exemplo.app.controller;

import com.exemplo.app.controller.dto.ErroResposta;
import com.exemplo.app.model.Aviso;
import com.exemplo.app.model.Linha;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/** Lê o que vem no endereço das páginas. O que falta chega nulo, e é tratado como mal escrito. */
public final class Endereco {

    private static final Pattern DATA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern PROJETO = Pattern.compile("\\d{1,18}");
    private static final Pattern PAGINA = Pattern.compile("[1-9]\\d{0,8}");
    private static final Pattern QUANTIDADE = Pattern.compile("\\d{1,8}");
    private static final String FORA = "fora";

    private Endereco() {
    }

    static LocalDate data(String texto) {
        return dataEscrita(texto).orElseThrow(Endereco::dataErrada);
    }

    /** Vazia se a data não existe ou está mal escrita. */
    public static Optional<LocalDate> dataEscrita(String texto) {
        // O Java também lê datas como +12026-01-01, que não é o que a página ensina a escrever.
        if (texto == null || !DATA.matcher(texto).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(texto));
        } catch (DateTimeException _) {
            return Optional.empty();
        }
    }

    static long projeto(String texto) {
        if (texto == null || !PROJETO.matcher(texto).matches()) {
            throw projetoNaoEncontrado();
        }
        return Long.parseLong(texto);
    }

    /** Nula para {@code linha=fora}: as ações que nenhuma linha conta. */
    static Linha linha(String texto) {
        return FORA.equals(texto) ? null : Arrays.stream(Linha.values())
                .filter(linha -> linha.name().toLowerCase(Locale.ROOT).equals(texto)).findFirst()
                .orElseThrow(Endereco::paginaNaoEncontrada);
    }

    static Aviso aviso(String texto) {
        return Arrays.stream(Aviso.values()).filter(aviso -> aviso.name().toLowerCase(Locale.ROOT).equals(texto)).findFirst()
                .orElseThrow(Endereco::paginaNaoEncontrada);
    }

    /** Sem número no endereço, é a primeira. */
    static int pagina(String texto) {
        if (texto == null) {
            return 1;
        }
        if (!PAGINA.matcher(texto).matches()) {
            throw paginaNaoEncontrada();
        }
        return Integer.parseInt(texto);
    }

    /** Quantas mensagens mostrar de um lado. */
    static int quantidade(String texto) {
        if (!QUANTIDADE.matcher(texto).matches()) {
            throw paginaNaoEncontrada();
        }
        return Integer.parseInt(texto);
    }

    static PedidoRecusado conversaNaoEncontrada() {
        return new PedidoRecusado(HttpStatus.NOT_FOUND, ErroResposta.CONVERSA_NAO_ENCONTRADA);
    }

    static PedidoRecusado paginaNaoEncontrada() {
        return new PedidoRecusado(HttpStatus.NOT_FOUND, ErroResposta.de(HttpStatus.NOT_FOUND.value()));
    }

    static PedidoRecusado projetoNaoEncontrado() {
        return new PedidoRecusado(HttpStatus.NOT_FOUND, ErroResposta.PROJETO_NAO_ENCONTRADO);
    }

    private static PedidoRecusado dataErrada() {
        return new PedidoRecusado(HttpStatus.BAD_REQUEST, ErroResposta.DATA_ERRADA);
    }
}
