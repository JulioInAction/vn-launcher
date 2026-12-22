-- Migración 9: título en inglés y secuelas de cada VN (orden por sagas y nombres localizados).
--
-- title_en: el título OFICIAL en inglés que VNDB da en su lista de títulos. NULL = no tiene o aún no se ha
-- leído (ver links_fetched_at). Sirve para el modo «Localizado» de Ajustes → Apariencia.
--
-- links_fetched_at: cuándo se pidieron a VNDB el título en inglés y las relaciones. NULL en todo lo que se
-- guardó con versiones anteriores: al arrancar, LinksBackfillService lo rellena en segundo plano (unas pocas
-- peticiones por lote de 50 novelas).
--
-- vn_relation: solo las secuelas y precuelas OFICIALES (seq = la otra es su secuela, preq = su precuela).
-- Ninguna otra relación cuenta para las sagas, ni tampoco las no oficiales. related_id no lleva clave foránea:
-- la otra novela suele no estar en la caché.
ALTER TABLE vn ADD COLUMN title_en TEXT;
ALTER TABLE vn ADD COLUMN links_fetched_at INTEGER;

CREATE TABLE vn_relation (
    vn_id      TEXT NOT NULL REFERENCES vn(id) ON DELETE CASCADE,
    related_id TEXT NOT NULL,
    relation   TEXT NOT NULL CHECK (relation IN ('seq', 'preq')),
    PRIMARY KEY (vn_id, related_id, relation)
);
