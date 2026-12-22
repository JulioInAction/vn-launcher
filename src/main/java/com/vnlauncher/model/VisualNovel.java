package com.vnlauncher.model;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Una novela visual en el modelo de la aplicación. A diferencia de VnDto (que copia el JSON),
 * aquí los nombres siguen las convenciones de Java, la descripción ya es texto plano
 * y la lista de desarrolladores nunca es null.
 *
 * @param released      fecha tal como la da VNDB: "2004-04-28", "2004", "TBA"... o null.
 * @param imageUrl      URL de la portada en VNDB; null si no tiene.
 * @param imagePath     portada descargada, RELATIVA a la carpeta de datos ("images/vn/v4.jpg");
 *                      null si aún no se ha descargado (p. ej. en resultados de búsqueda).
 * @param imageSexual   0..2, null si no hay portada.
 * @param imageViolence 0..2, null si no hay portada.
 * @param titleEn       título OFICIAL en inglés (lista de títulos de VNDB); null si no tiene o no se ha leído.
 * @param relations     secuelas y precuelas oficiales que trajo VNDB al pedir la VN. Solo viaja hacia la base de
 *                      datos: lo que se LEE de ella viene vacío (las de la biblioteca, juntas, en
 *                      {@code LibraryService.sagaLinks}).
 * @param linksFetched  si {@code titleEn} y {@code relations} son datos de VNDB (aunque estén vacíos) y no
 *                      simplemente «no pedidos»: así no se borran los guardados al guardar una VN sin ellos.
 */
public record VisualNovel(
        String id,
        String title,
        String altTitle,
        String description,
        String released,
        String imageUrl,
        String imagePath,
        Double imageSexual,
        Double imageViolence,
        List<Developer> developers,
        String titleEn,
        List<VnRelation> relations,
        boolean linksFetched
) {
    /**
     * Constructor compacto de record: se ejecuta antes de asignar los campos.
     * Lo usamos para hacer una copia inmutable de la lista (así nadie puede modificarla desde fuera).
     */
    public VisualNovel {
        developers = developers == null ? List.of() : List.copyOf(developers);
        relations = relations == null ? List.of() : List.copyOf(relations);
    }

    /** Sin título en inglés ni relaciones (lo que se sabía antes de la 1.1). */
    public VisualNovel(String id, String title, String altTitle, String description, String released,
                       String imageUrl, String imagePath, Double imageSexual, Double imageViolence,
                       List<Developer> developers) {
        this(id, title, altTitle, description, released, imageUrl, imagePath, imageSexual, imageViolence,
                developers, null, List.of(), false);
    }

    /** "Key, Visual Arts" o cadena vacía si no hay desarrolladores. */
    public String developerNames() {
        return developers.stream().map(Developer::name).collect(Collectors.joining(", "));
    }
}
