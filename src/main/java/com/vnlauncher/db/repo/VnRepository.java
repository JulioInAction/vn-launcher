package com.vnlauncher.db.repo;

import com.vnlauncher.db.Database;
import com.vnlauncher.model.Developer;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.model.VnRelation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Acceso a la caché de VNs de VNDB: tablas vn, developer y vn_developer. */
public class VnRepository {

    private final Database db;

    public VnRepository(Database db) {
        this.db = db;
    }

    /**
     * Guarda la VN y sus desarrolladores (inserta o actualiza), todo en una transacción.
     *
     * <p>Usa "UPSERT" de SQLite: {@code INSERT ... ON CONFLICT(id) DO UPDATE}. Si la VN no existe
     * se inserta; si ya existe, se actualizan sus columnas con los valores nuevos ("excluded" es la
     * fila que intentábamos insertar). Así no hay que consultar antes si existe.
     *
     * <p>Hay columnas que el UPDATE NO toca a propósito: characters_fetched_at (es nuestro control
     * de caché). Y image_path solo se conserva si la URL de la portada no ha cambiado: si VNDB
     * cambió la portada, la ruta local ya no vale y se pone a NULL para que se descargue la nueva.
     */
    public void save(VisualNovel vn, Instant fetchedAt) throws SQLException {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO vn (id, title, alt_title, description, released,
                                    image_url, image_sexual, image_violence, fetched_at,
                                    last_viewed_at, title_en, links_fetched_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(id) DO UPDATE SET
                        title          = excluded.title,
                        alt_title      = excluded.alt_title,
                        description    = excluded.description,
                        released       = excluded.released,
                        image_path     = CASE WHEN vn.image_url IS excluded.image_url
                                              THEN vn.image_path ELSE NULL END,
                        image_url      = excluded.image_url,
                        image_sexual   = excluded.image_sexual,
                        image_violence = excluded.image_violence,
                        fetched_at     = excluded.fetched_at,
                        last_viewed_at = excluded.last_viewed_at,
                        title_en       = CASE WHEN excluded.links_fetched_at IS NOT NULL
                                              THEN excluded.title_en ELSE vn.title_en END,
                        links_fetched_at = COALESCE(excluded.links_fetched_at, vn.links_fetched_at)
                    """)) {
                // "IS" en vez de "=" en el CASE: en SQL, NULL = NULL no es verdadero, pero NULL IS NULL sí.
                ps.setString(1, vn.id());
                ps.setString(2, vn.title());
                ps.setString(3, vn.altTitle());
                ps.setString(4, vn.description());
                ps.setString(5, vn.released());
                ps.setString(6, vn.imageUrl());
                VnRows.setNullableDouble(ps, 7, vn.imageSexual());
                VnRows.setNullableDouble(ps, 8, vn.imageViolence());
                ps.setLong(9, fetchedAt.getEpochSecond());
                ps.setLong(10, fetchedAt.getEpochSecond()); // guardarla es verla: empieza la cuenta de 30 días
                ps.setString(11, vn.titleEn());
                if (vn.linksFetched()) {
                    ps.setLong(12, fetchedAt.getEpochSecond());
                } else {
                    ps.setNull(12, java.sql.Types.INTEGER); // sin datos de VNDB: no se pisa lo que hubiera
                }
                ps.executeUpdate();
            }
            saveDevelopers(conn, vn);
            if (vn.linksFetched()) {
                replaceRelations(conn, vn.id(), vn.relations());
            }
        });
    }

    /**
     * Pone el título en inglés y las secuelas y precuelas de una VN que ya está guardada (el relleno de las
     * novelas anteriores a la 1.1, ver LinksBackfillService). Si la VN no existe, no hace nada.
     */
    public void saveLinks(String vnId, String titleEn, List<VnRelation> relations, Instant fetchedAt)
            throws SQLException {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE vn SET title_en = ?, links_fetched_at = ? WHERE id = ?")) {
                ps.setString(1, titleEn);
                ps.setLong(2, fetchedAt.getEpochSecond());
                ps.setString(3, vnId);
                if (ps.executeUpdate() > 0) {
                    replaceRelations(conn, vnId, relations);
                }
            }
        });
    }

    private static void replaceRelations(Connection conn, String vnId, List<VnRelation> relations)
            throws SQLException {
        try (PreparedStatement delete = conn.prepareStatement("DELETE FROM vn_relation WHERE vn_id = ?");
             PreparedStatement insert = conn.prepareStatement(
                     "INSERT OR IGNORE INTO vn_relation (vn_id, related_id, relation) VALUES (?, ?, ?)")) {
            delete.setString(1, vnId);
            delete.executeUpdate();
            for (VnRelation relation : relations) {
                insert.setString(1, vnId);
                insert.setString(2, relation.relatedId());
                insert.setString(3, relation.kind().code());
                insert.executeUpdate();
            }
        }
    }

    /** Las novelas de la biblioteca a las que aún no se les ha pedido el título en inglés y las relaciones. */
    public List<String> libraryIdsWithoutLinks(int limit) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT v.id FROM vn v JOIN library_entry l ON l.vn_id = v.id
                     WHERE v.links_fetched_at IS NULL ORDER BY l.added_at LIMIT ?
                     """)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<String> ids = new ArrayList<>();
                while (rs.next()) {
                    ids.add(rs.getString(1));
                }
                return ids;
            }
        }
    }

    /** Las secuelas y precuelas oficiales de TODAS las novelas de la biblioteca, por id de novela. */
    public Map<String, List<VnRelation>> libraryRelations() throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT r.vn_id, r.related_id, r.relation FROM vn_relation r
                     JOIN library_entry l ON l.vn_id = r.vn_id ORDER BY r.vn_id, r.related_id
                     """);
             ResultSet rs = ps.executeQuery()) {
            Map<String, List<VnRelation>> byVn = new HashMap<>();
            while (rs.next()) {
                VnRelation.Kind kind = VnRelation.Kind.fromCode(rs.getString(3));
                if (kind != null) {
                    byVn.computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                            .add(new VnRelation(rs.getString(2), kind));
                }
            }
            return byVn;
        }
    }

    private void saveDevelopers(Connection conn, VisualNovel vn) throws SQLException {
        try (PreparedStatement upsertDev = conn.prepareStatement("""
                     INSERT INTO developer (id, name, original) VALUES (?, ?, ?)
                     ON CONFLICT(id) DO UPDATE SET name = excluded.name, original = excluded.original
                     """);
             PreparedStatement deleteLinks = conn.prepareStatement("DELETE FROM vn_developer WHERE vn_id = ?");
             PreparedStatement insertLink = conn.prepareStatement(
                     "INSERT INTO vn_developer (vn_id, developer_id) VALUES (?, ?)")) {

            // Borrar y volver a crear los enlaces es más simple que calcular cuáles sobran o faltan.
            deleteLinks.setString(1, vn.id());
            deleteLinks.executeUpdate();

            for (Developer dev : vn.developers()) {
                upsertDev.setString(1, dev.id());
                upsertDev.setString(2, dev.name());
                upsertDev.setString(3, dev.original());
                upsertDev.executeUpdate();

                insertLink.setString(1, vn.id());
                insertLink.setString(2, dev.id());
                insertLink.executeUpdate();
            }
        }
    }

    public Optional<VisualNovel> findById(String id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT " + VnRows.COLUMNS + " FROM vn v WHERE v.id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                List<Developer> devs = VnRows.loadDevelopers(conn, "vd.vn_id = ?", id)
                        .getOrDefault(id, List.of());
                return Optional.of(VnRows.map(rs, devs));
            }
        }
    }

    /** Cuándo se pidieron a VNDB los datos de esta VN (al añadirla o con "Actualizar desde VNDB"). */
    public Optional<Instant> fetchedAt(String id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT fetched_at FROM vn WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(Instant.ofEpochSecond(rs.getLong(1))) : Optional.empty();
            }
        }
    }

    /** Apunta que la VN se ha visto ahora (vista previa, o quitada de la biblioteca): la limpieza de la caché cuenta desde aquí. */
    public void markViewed(String id, Instant viewedAt) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE vn SET last_viewed_at = ? WHERE id = ?")) {
            ps.setLong(1, viewedAt.getEpochSecond());
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }

    /** Cuándo se vio por última vez (vacío si no está en la caché). */
    public Optional<Instant> lastViewedAt(String id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT last_viewed_at FROM vn WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                long seconds = rs.getLong(1);
                return rs.wasNull() ? Optional.empty() : Optional.of(Instant.ofEpochSecond(seconds));
            }
        }
    }

    /** Apunta dónde se ha guardado la portada (ruta relativa a la carpeta de datos). */
    public void updateImagePath(String id, String imagePath) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE vn SET image_path = ? WHERE id = ?")) {
            ps.setString(1, imagePath);
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }
}
