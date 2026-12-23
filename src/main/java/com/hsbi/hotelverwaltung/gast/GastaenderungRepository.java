// Ben
package com.hsbi.hotelverwaltung.gast;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

// Abfragen auf das Änderungsprotokoll der Gästeprofile (UC11, UC12).
public interface GastaenderungRepository extends JpaRepository<Gastaenderung, Integer> {

    // Die 50 neuesten Einträge, neuester zuerst. Bei gleicher Uhrzeit der zuletzt gespeicherte zuerst.
    // Daraus macht der GastService die Liste "Zuletzt geändert" (jeder Gast nur einmal).
    List<Gastaenderung> findTop50ByOrderByZeitpunktDescAenderungsNrDesc();

    // Alle Einträge ab einem Zeitpunkt, z. B. ab heute 0 Uhr für die Kennzahl "Heute geändert".
    List<Gastaenderung> findByZeitpunktGreaterThanEqual(LocalDateTime ab);
}
