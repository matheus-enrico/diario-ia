package com.exemplo.app.controller;

import com.exemplo.app.service.leitura.Rodada;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Só dos testes: rotas que falham de propósito, com um erro que traz o texto recebido. */
@Controller
public class RotasDeTeste {

    private final JdbcClient banco;
    private final Rodada rodada;

    RotasDeTeste(@Qualifier("gravacao") JdbcClient banco, Rodada rodada) {
        this.banco = banco;
        this.rodada = rodada;
    }

    /** Escreve bastante e só quebra no fim da página. */
    @GetMapping("/teste/quebrada")
    String quebrada(@RequestParam(defaultValue = "") String texto, Model pagina) {
        pagina.addAttribute("item", new Item(texto));
        return "quebrada";
    }

    @GetMapping("/teste/numero")
    String numero(@RequestParam int numero) {
        return "inicio";
    }

    @GetMapping("/teste/thread")
    ResponseEntity<Void> thread(@RequestParam String texto) throws InterruptedException {
        Thread solta = new Thread(() -> new Item(texto).estoura(), "solta");
        solta.start();
        solta.join();
        return ResponseEntity.noContent().build();
    }

    /** O banco passa a recusar toda ação, com um erro que traz o texto. */
    @GetMapping("/teste/banco")
    ResponseEntity<Void> banco(@RequestParam String texto) {
        banco.sql("CREATE TRIGGER recusa BEFORE INSERT ON acao BEGIN SELECT RAISE(ABORT, '" + texto + "'); END").update();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/teste/rodada")
    ResponseEntity<Void> rodada() {
        rodada.executa();
        return ResponseEntity.noContent().build();
    }

    public record Item(String texto) {

        public String estoura() {
            throw new IllegalStateException("detalhe técnico " + texto);
        }
    }
}
