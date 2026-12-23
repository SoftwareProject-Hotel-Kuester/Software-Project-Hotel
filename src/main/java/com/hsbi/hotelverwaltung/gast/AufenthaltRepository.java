// Ben
package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

// Abfragen auf die gemeinsame Buchungs-Tabelle, die nur die Aufenthaltshistorie braucht (UC13).
// Eigenes Repository, damit das gemeinsame domain.BuchungRepository unverändert bleibt
// (so wie GastprofilRepository für UC11/UC12).
public interface AufenthaltRepository extends JpaRepository<Buchung, Integer> {

    // Alle Buchungen eines Gastes, die neuesten zuerst (UC13, Schritt 4).
    // "OrderByAnreiseDesc" = nach Anreisedatum sortiert, absteigend (spätestes Datum oben).
    // Bekommt: den Gast.
    // Gibt zurück: Liste seiner Buchungen, egal mit welchem Status (leer, wenn er keine hat).
    List<Buchung> findByGastOrderByAnreiseDesc(Gast gast);

    // Die letzten Aufenthalte aller Gäste: Buchungen mit einem der Status, angereist bis zu einem Tag,
    // neueste Anreise zuerst (bei gleichem Tag die neuere Buchung zuerst). Höchstens 20.
    // Für die Liste "Letzte Aufenthalte" auf der Seite Aufenthaltshistorie.
    List<Buchung> findTop20ByStatusInAndAnreiseLessThanEqualOrderByAnreiseDescBuchungsNrDesc(
            Collection<Buchungsstatus> status, LocalDate bis);

    // Zählt Buchungen mit einem Status, z. B. EINGECHECKT = Gäste, die gerade im Haus sind.
    long countByStatus(Buchungsstatus status);

    // Zählt Buchungen mit einem der Status, egal wann.
    long countByStatusIn(Collection<Buchungsstatus> status);

    // Zählt Buchungen mit einem der Status und Anreise im Zeitraum (beide Tage zählen mit).
    long countByStatusInAndAnreiseBetween(Collection<Buchungsstatus> status, LocalDate von, LocalDate bis);
}
