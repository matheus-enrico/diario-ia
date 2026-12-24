package com.exemplo.app.model;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Mede muitos casos em paralelo e para no primeiro lento, sem esperar os outros. Em paralelo uma thread atrapalha a outra, e
 * por isso o suspeito é medido de novo, sozinho; se era só a disputa, a busca segue de onde parou.
 *
 * <p>Quem passa do limite de processador num caso só é suspeito mesmo sem ter acabado: um laço que não acaba não aceita
 * interrupção, e a thread dele fica para trás.
 */
final class PrimeiroLento<T> {

    private static final Duration ESPERA = Duration.ofMillis(50);
    private static final ThreadMXBean PROCESSADOR = ManagementFactory.getThreadMXBean();

    private final List<T> casos;
    private final long limite;
    private final AtomicInteger proximo = new AtomicInteger();

    private PrimeiroLento(List<T> casos, Duration limite) {
        this.casos = casos;
        this.limite = limite.toNanos();
    }

    static <T> Optional<T> procura(List<T> casos, Duration limite, Predicate<T> suspeito, Predicate<T> lento) throws InterruptedException {
        PrimeiroLento<T> busca = new PrimeiroLento<>(casos, limite);
        while (busca.proximo.get() < casos.size()) {
            for (Suspeita<T> achada : busca.rodada(Runtime.getRuntime().availableProcessors(), suspeito)) {
                // A medida que passou do limite é a que se repete: a outra pode usar um texto que não prende.
                Predicate<T> sozinho = achada.passouDoLimite() ? suspeito : lento;
                if (!new PrimeiroLento<>(List.of(achada.caso()), limite).rodada(1, sozinho).isEmpty()) {
                    return Optional.of(achada.caso());
                }
            }
        }
        return Optional.empty();
    }

    /** Mede até acabarem os casos ou aparecer um suspeito. */
    private Queue<Suspeita<T>> rodada(int threads, Predicate<T> suspeito) throws InterruptedException {
        Rodada rodada = new Rodada(suspeito);
        List<Medidor> medindo = new ArrayList<>(IntStream.range(0, threads).mapToObj(i -> new Medidor(rodada)).toList());
        medindo.forEach(Medidor::start);
        while (!medindo.isEmpty()) {
            medindo.getFirst().join(ESPERA);
            medindo.removeIf(Medidor::acabouOuPassouDoLimite);
        }
        if (!rodada.erros.isEmpty()) {
            throw new IllegalStateException(rodada.erros.peek());
        }
        return rodada.suspeitos;
    }

    private record Suspeita<T>(T caso, boolean passouDoLimite) {}

    private final class Rodada {

        private final Predicate<T> suspeito;
        private final Queue<Suspeita<T>> suspeitos = new ConcurrentLinkedQueue<>();
        private final Queue<Throwable> erros = new ConcurrentLinkedQueue<>();

        Rodada(Predicate<T> suspeito) {
            this.suspeito = suspeito;
        }

        boolean segue() {
            return suspeitos.isEmpty() && erros.isEmpty();
        }
    }

    private record Medida<T>(T caso, long comeco) {}

    private final class Medidor extends Thread {

        private final Rodada rodada;
        private volatile Medida<T> atual;

        Medidor(Rodada rodada) {
            this.rodada = rodada;
            setDaemon(true);
        }

        @Override
        public void run() {
            while (rodada.segue()) {
                int i = proximo.getAndIncrement();
                if (i >= casos.size()) {
                    return;
                }
                mede(casos.get(i));
            }
        }

        private void mede(T caso) {
            atual = new Medida<>(caso, PROCESSADOR.getCurrentThreadCpuTime());
            try {
                if (rodada.suspeito.test(caso)) {
                    rodada.suspeitos.add(new Suspeita<>(caso, false));
                }
            } catch (Throwable erro) {
                rodada.erros.add(new IllegalStateException(caso.toString(), erro));
            }
        }

        boolean acabouOuPassouDoLimite() {
            Medida<T> medida = atual;
            if (isAlive() && medida != null && PROCESSADOR.getThreadCpuTime(threadId()) - medida.comeco() >= limite) {
                rodada.suspeitos.add(new Suspeita<>(medida.caso(), true));
                return true;
            }
            return !isAlive();
        }
    }
}
