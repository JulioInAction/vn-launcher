package com.vnlauncher.service;

import com.vnlauncher.model.LibraryItem;
import com.vnlauncher.model.VnRelation;
import com.vnlauncher.util.Messages;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Órdenes posibles de la biblioteca ("Ordenar por"). Cada uno lleva su Comparator: el objeto que
 * sabe decir cuál de dos elementos va antes. Se combinan con thenComparing para desempatar.
 */
public enum LibrarySort {

    LAST_PLAYED(Messages.text("sort.ultimo_jugado"),
            // nullsLast: las que nunca se han jugado (lastPlayedAt null) van al final
            Comparator.comparing((LibraryItem i) -> i.entry().lastPlayedAt(),
                    Comparator.nullsLast(Comparator.<Instant>reverseOrder()))),
    // "Todos iguales" (devuelve 0): así decide el desempate por título de comparator().
    // (Una constante de enum no puede usar BY_TITLE aquí: aún no está inicializado.)
    TITLE(Messages.text("sort.titulo"), (a, b) -> 0),
    RECENTLY_ADDED(Messages.text("sort.anadida_recientemente"),
            Comparator.comparing((LibraryItem i) -> i.entry().addedAt()).reversed()),
    PLAY_TIME(Messages.text("sort.tiempo_jugado"),
            Comparator.comparingLong(LibraryItem::playSeconds).reversed());

    /** Desempate común: por título, sin distinguir mayúsculas. */
    private static final Comparator<LibraryItem> BY_TITLE =
            Comparator.comparing(i -> i.entry().vn().title(), String.CASE_INSENSITIVE_ORDER);

    private final String label;
    private final Comparator<LibraryItem> comparator;

    LibrarySort(String label, Comparator<LibraryItem> comparator) {
        this.label = label;
        this.comparator = comparator;
    }

    /** El orden guardado en Ajustes; «Último jugado» si el texto no es ninguno de los conocidos. */
    public static LibrarySort fromSetting(String value) {
        for (LibrarySort sort : values()) {
            if (sort.name().equals(value)) {
                return sort;
            }
        }
        return LAST_PLAYED;
    }

    public String label() {
        return label;
    }

    public Comparator<LibraryItem> comparator() {
        return comparator.thenComparing(BY_TITLE);
    }

    /**
     * Ordena la biblioteca. «Título» tiene en cuenta las sagas (ver {@link SagaOrder}), que dependen de todas
     * las novelas a la vez; los demás órdenes comparan de dos en dos.
     *
     * @param links las secuelas y precuelas oficiales de cada novela (por id); vacío si no se conocen
     */
    public List<LibraryItem> sort(List<LibraryItem> items, Map<String, List<VnRelation>> links) {
        if (this == TITLE) {
            return SagaOrder.order(items, links);
        }
        return items.stream().sorted(comparator()).toList();
    }
}
