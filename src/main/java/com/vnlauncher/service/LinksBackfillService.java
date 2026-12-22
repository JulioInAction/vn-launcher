package com.vnlauncher.service;

import com.vnlauncher.api.VndbClient;
import com.vnlauncher.api.VndbException;
import com.vnlauncher.api.dto.VnDto;
import com.vnlauncher.db.repo.VnRepository;

import java.sql.SQLException;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Rellena, para las novelas de la biblioteca guardadas con versiones anteriores a la 1.1, el título en
 * inglés y las secuelas y precuelas oficiales (lo que necesitan el orden por sagas y los nombres
 * localizados). Una petición a VNDB por cada 50 novelas, con el límite de peticiones compartido con el
 * resto de la app.
 *
 * <p>Nunca molesta: si no hay conexión o VNDB falla, se para y vuelve a intentarlo en el próximo arranque.
 */
public class LinksBackfillService {

    private static final System.Logger LOG = System.getLogger(LinksBackfillService.class.getName());

    private final VndbClient vndb;
    private final VnRepository vns;
    private final Clock clock;

    public LinksBackfillService(VndbClient vndb, VnRepository vns, Clock clock) {
        this.vndb = vndb;
        this.vns = vns;
        this.clock = clock;
    }

    /**
     * Rellena todo lo que falte, por lotes. Llamar en segundo plano.
     *
     * @return cuántas novelas se han rellenado (0 si no faltaba nada o no se pudo)
     */
    public int fillMissing() {
        int filled = 0;
        try {
            while (true) {
                List<String> ids = vns.libraryIdsWithoutLinks(VndbClient.LINKS_BATCH);
                if (ids.isEmpty()) {
                    return filled;
                }
                List<VnDto> found = vndb.vnLinks(ids);
                Set<String> answered = new HashSet<>();
                for (VnDto dto : found) {
                    answered.add(dto.id());
                    vns.saveLinks(dto.id(), VnLinks.englishTitle(dto.titles()),
                            VnLinks.officialSequels(dto.relations()), clock.instant());
                    filled++;
                }
                // Las que VNDB ya no tiene (borradas o fusionadas): se marcan como leídas, sin datos, o se
                // pedirían para siempre
                for (String id : ids) {
                    if (!answered.contains(id)) {
                        vns.saveLinks(id, null, List.of(), clock.instant());
                        filled++;
                    }
                }
            }
        } catch (VndbException | SQLException | RuntimeException e) {
            LOG.log(System.Logger.Level.INFO,
                    "No se pudo rellenar el título en inglés y las secuelas; se reintentará al arrancar: {0}", e.toString());
            return filled;
        }
    }
}
