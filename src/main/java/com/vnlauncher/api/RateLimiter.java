package com.vnlauncher.api;

import com.vnlauncher.util.Sleeper;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Limitador de peticiones con "ventana deslizante": como mucho {@code maxRequests}
 * peticiones en cualquier intervalo de duración {@code window}.
 *
 * <p>No es una ventana fija (contar y poner a cero cada 5 minutos): esa dejaría pasar 400 peticiones
 * seguidas en el cambio de bloque, y VNDB cortaría.
 */
public class RateLimiter {

    private static final System.Logger LOG = System.getLogger(RateLimiter.class.getName());

    private final int maxRequests;
    private final Duration window;
    private final InstantSource clock;
    private final Sleeper sleeper;
    private final Deque<Instant> recent = new ConcurrentLinkedDeque<>();

    public RateLimiter(int maxRequests, Duration window, InstantSource clock, Sleeper sleeper) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests debe ser > 0");
        }
        this.maxRequests = maxRequests;
        this.window = window;
        this.clock = clock;
        this.sleeper = sleeper;
    }

    /**
     * Peticiones hechas dentro de la ventana actual (p. ej. en los últimos 5 minutos).
     *
     * <p>No es synchronized a propósito: acquire() puede pasar minutos con el candado cogido y la
     * interfaz llama a este método. Por eso la cola es una ConcurrentLinkedDeque.
     */
    public int recentCount() {
        Instant windowStart = clock.instant().minus(window);
        return (int) recent.stream().filter(t -> t.isAfter(windowStart)).count();
    }

    /**
     * Cuánto habría que esperar AHORA para hacer una petición: cero si hay hueco; si la ventana
     * está llena, hasta que caduque la más antigua. Tampoco bloquea (como recentCount): la
     * interfaz lo usa para mostrar la cuenta atrás del aviso de límite.
     */
    public Duration timeUntilAvailable() {
        Instant now = clock.instant();
        Instant windowStart = now.minus(window);
        List<Instant> inWindow = recent.stream().filter(t -> t.isAfter(windowStart)).sorted().toList();
        if (inWindow.size() < maxRequests) {
            return Duration.ZERO;
        }
        // Hay que esperar a que salgan las sobrantes: la que ocupa el puesto (n - max) caduca la última
        Instant freesSlot = inWindow.get(inWindow.size() - maxRequests).plus(window);
        return Duration.between(now, freesSlot);
    }

    /**
     * Bloquea el hilo actual hasta que se pueda hacer una petición, y la registra.
     *
     * <p>Los hilos entran de uno en uno; mientras uno espera, los demás tampoco podrían hacer su petición.
     */
    public synchronized void acquire() throws InterruptedException {
        while (true) {
            Instant now = clock.instant();
            Instant windowStart = now.minus(window);

            while (!recent.isEmpty() && !recent.peekFirst().isAfter(windowStart)) {
                recent.pollFirst();
            }

            if (recent.size() < maxRequests) {
                recent.addLast(now);
                return;
            }

            Duration wait = Duration.between(now, recent.peekFirst().plus(window));
            LOG.log(System.Logger.Level.INFO,
                    "Límite de VNDB alcanzado; esperando {0} s", wait.toSeconds() + 1);
            sleeper.sleep(wait);
        }
    }
}
