package com.vnlauncher.util;

import java.time.Duration;

/**
 * Abstracción de "esperar X tiempo".
 *
 * <p>Los tests pasan uno falso que adelanta un reloj en vez de esperar.
 */
@FunctionalInterface
public interface Sleeper {

    void sleep(Duration duration) throws InterruptedException;

    static Sleeper real() {
        return Thread::sleep;
    }
}
