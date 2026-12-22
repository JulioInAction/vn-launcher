package com.vnlauncher.service;

import com.vnlauncher.model.LibraryItem;
import com.vnlauncher.model.VnRelation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * El orden por «Título» con las sagas: las novelas unidas por secuelas y precuelas OFICIALES salen juntas
 * y en orden de lectura (precuela antes que secuela), no por orden alfabético.
 *
 * <ol>
 *   <li>Una saga es un grupo de novelas conectadas por esas relaciones. Cuenta también el eslabón que no
 *       está en la biblioteca: si A y C son secuelas de B, quedan juntas aunque B no esté. Una novela sin
 *       relaciones es una saga de una sola.</li>
 *   <li>Dentro de la saga, precuela antes que secuela; si hay ramas o empate, por fecha de salida y luego
 *       por título. Con un ciclo (datos raros) no se cuelga: lo que queda va por fecha y título.</li>
 *   <li>Las sagas y las sueltas se ordenan entre sí por el título (romanizado) de su PRIMERA novela.</li>
 * </ol>
 * Lógica pura, sin interfaz: recibe las novelas y las relaciones y devuelve el orden.
 */
public final class SagaOrder {

    private static final Comparator<LibraryItem> BY_TITLE = Comparator
            .<LibraryItem, String>comparing(i -> i.entry().vn().title(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(i -> i.entry().vn().id());
    /** Primero la fecha de salida (los «TBA» y los que no la tienen, al final) y luego el título. */
    private static final Comparator<LibraryItem> BY_RELEASE = Comparator
            .<LibraryItem, String>comparing(i -> releaseKey(i.entry().vn().released()))
            .thenComparing(BY_TITLE);

    private SagaOrder() {
    }

    /**
     * @param items las novelas de la biblioteca (en cualquier orden)
     * @param links las secuelas y precuelas oficiales de cada una, por su id; puede faltar alguna
     * @return las mismas novelas, ordenadas
     */
    public static List<LibraryItem> order(List<LibraryItem> items, Map<String, List<VnRelation>> links) {
        Map<String, LibraryItem> byId = new HashMap<>();
        for (LibraryItem item : items) {
            byId.put(item.entry().vn().id(), item);
        }

        // Aristas «de → a»: «a» es la secuela de «de». «seq» dice que la otra es mi secuela; «preq», mi precuela.
        Map<String, Set<String>> next = new HashMap<>();
        Map<String, Set<String>> previous = new HashMap<>();
        Map<String, Set<String>> neighbours = new HashMap<>();
        for (Map.Entry<String, List<VnRelation>> entry : links.entrySet()) {
            String self = entry.getKey();
            for (VnRelation relation : entry.getValue()) {
                String from = relation.kind() == VnRelation.Kind.SEQUEL ? self : relation.relatedId();
                String to = relation.kind() == VnRelation.Kind.SEQUEL ? relation.relatedId() : self;
                if (from.equals(to)) {
                    continue; // una novela no es su propia secuela
                }
                next.computeIfAbsent(from, k -> new LinkedHashSet<>()).add(to);
                previous.computeIfAbsent(to, k -> new LinkedHashSet<>()).add(from);
                neighbours.computeIfAbsent(from, k -> new LinkedHashSet<>()).add(to);
                neighbours.computeIfAbsent(to, k -> new LinkedHashSet<>()).add(from);
            }
        }

        // Cada novela, en su saga (componente conexa, contando también las novelas de fuera de la biblioteca)
        List<List<LibraryItem>> sagas = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (LibraryItem item : items) {
            String id = item.entry().vn().id();
            if (!seen.add(id)) {
                continue;
            }
            Set<String> component = new LinkedHashSet<>();
            collect(id, neighbours, component);
            seen.addAll(component);
            sagas.add(inReadingOrder(component, byId, next, previous));
        }

        sagas.removeIf(List::isEmpty);
        sagas.sort(Comparator.comparing((List<LibraryItem> saga) -> saga.getFirst(), BY_TITLE));
        List<LibraryItem> result = new ArrayList<>(items.size());
        sagas.forEach(result::addAll);
        return result;
    }

    /** Todas las novelas conectadas con {@code start} (sin recursión: una saga larga no desborda la pila). */
    private static void collect(String start, Map<String, Set<String>> neighbours, Set<String> into) {
        List<String> pending = new ArrayList<>(List.of(start));
        while (!pending.isEmpty()) {
            String id = pending.removeLast();
            if (into.add(id)) {
                pending.addAll(neighbours.getOrDefault(id, Set.of()));
            }
        }
    }

    /**
     * Las novelas de la biblioteca de una saga, en orden de lectura: se recorre la cadena de secuelas
     * (también por las novelas que no están en la biblioteca) sacando siempre antes a las que no tienen
     * precuela pendiente, y entre las que se pueden sacar, la más antigua.
     */
    private static List<LibraryItem> inReadingOrder(Set<String> component, Map<String, LibraryItem> byId,
                                                    Map<String, Set<String>> next, Map<String, Set<String>> previous) {
        Map<String, Integer> pendingPrevious = new HashMap<>();
        for (String id : component) {
            pendingPrevious.put(id, (int) previous.getOrDefault(id, Set.of()).stream()
                    .filter(component::contains).count());
        }
        // Las de fuera de la biblioteca no tienen datos: van las últimas entre las que se pueden sacar,
        // pero eso solo afecta al orden en que se desbloquean las demás
        Comparator<String> priority = Comparator.<String, LibraryItem>comparing(byId::get,
                Comparator.nullsLast(BY_RELEASE)).thenComparing(Comparator.naturalOrder());
        PriorityQueue<String> ready = new PriorityQueue<>(priority);
        pendingPrevious.forEach((id, count) -> {
            if (count == 0) {
                ready.add(id);
            }
        });

        List<LibraryItem> ordered = new ArrayList<>();
        Set<String> done = new HashSet<>();
        while (done.size() < component.size()) {
            if (ready.isEmpty()) {
                // Ciclo (VNDB con datos raros): se sigue por el más antiguo de los que quedan
                component.stream().filter(id -> !done.contains(id)).min(priority).ifPresent(ready::add);
            }
            String id = ready.poll();
            if (!done.add(id)) {
                continue;
            }
            LibraryItem item = byId.get(id);
            if (item != null) {
                ordered.add(item);
            }
            for (String following : next.getOrDefault(id, Set.of())) {
                if (component.contains(following) && pendingPrevious.merge(following, -1, Integer::sum) == 0
                        && !done.contains(following)) {
                    ready.add(following);
                }
            }
        }
        return ordered;
    }

    /** Las fechas de VNDB son «2008-07-04», «2008» o «TBA»: como texto ya ordenan bien; sin fecha, al final. */
    private static String releaseKey(String released) {
        return released == null || released.isBlank() ? "\uFFFF" : released;
    }
}
