package com.vnlauncher.service;

import com.vnlauncher.api.dto.RelationDto;
import com.vnlauncher.api.dto.TitleDto;
import com.vnlauncher.model.VnRelation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Saca de lo que manda VNDB (lista de títulos y de relaciones) lo único que usa la app: el título
 * oficial en inglés y las secuelas y precuelas OFICIALES.
 */
public final class VnLinks {

    private VnLinks() {
    }

    /** El título oficial en inglés, o null si no hay. Un título de fans (no oficial) no cuenta. */
    public static String englishTitle(List<TitleDto> titles) {
        if (titles == null) {
            return null;
        }
        return titles.stream()
                .filter(t -> "en".equals(t.lang()) && Boolean.TRUE.equals(t.official()))
                .map(TitleDto::title)
                .filter(t -> t != null && !t.isBlank())
                .findFirst().orElse(null);
    }

    /**
     * Las secuelas y precuelas oficiales. Cualquier otra cosa se descarta: las relaciones no oficiales
     * (una obra de fans que se declara «precuela») no cuentan en absoluto, y tampoco las de personajes
     * compartidos, fandiscs, historias paralelas, mismo universo...
     */
    public static List<VnRelation> officialSequels(List<RelationDto> relations) {
        if (relations == null) {
            return List.of();
        }
        Set<VnRelation> result = new LinkedHashSet<>(); // sin repetidos
        for (RelationDto relation : relations) {
            VnRelation.Kind kind = VnRelation.Kind.fromCode(relation.relation());
            if (kind != null && Boolean.TRUE.equals(relationOfficial(relation)) && relation.id() != null
                    && !relation.id().isBlank()) {
                result.add(new VnRelation(relation.id(), kind));
            }
        }
        return new ArrayList<>(result);
    }

    private static Boolean relationOfficial(RelationDto relation) {
        return relation.relationOfficial();
    }
}
