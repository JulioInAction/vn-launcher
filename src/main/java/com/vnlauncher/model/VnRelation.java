package com.vnlauncher.model;

/**
 * Una secuela o precuela OFICIAL de una VN, tal como la cuenta VNDB. Es lo único que cuenta para
 * formar sagas: las demás relaciones (personajes compartidos, fandiscs, historias paralelas...) y todas
 * las no oficiales se descartan al guardar.
 *
 * @param relatedId el id de la otra novela ("v5922"); suele no estar en la biblioteca
 * @param kind      qué es la OTRA novela respecto a esta
 */
public record VnRelation(String relatedId, Kind kind) {

    public enum Kind {
        /** La otra es la secuela de esta (VNDB: «seq»). */
        SEQUEL("seq"),
        /** La otra es la precuela de esta (VNDB: «preq»). */
        PREQUEL("preq");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        /** Como lo escribe VNDB y como se guarda en la base de datos. */
        public String code() {
            return code;
        }

        /** «seq» → SEQUEL, «preq» → PREQUEL; null para cualquier otra cosa. */
        public static Kind fromCode(String code) {
            for (Kind kind : values()) {
                if (kind.code.equals(code)) {
                    return kind;
                }
            }
            return null;
        }
    }
}
