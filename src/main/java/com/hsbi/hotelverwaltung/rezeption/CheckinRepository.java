// Ben
package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

// Abfragen auf die gemeinsame Buchungs-Tabelle, die nur die Rezeption braucht (UC22, UC23).
// Eigenes Repository, damit das gemeinsame domain.BuchungRepository unverändert bleibt.
public interface CheckinRepository extends JpaRepository<Buchung, Integer> {

    // Buchungen mit einem Status, deren Anreise spätestens am Stichtag liegt
    // und deren Abreise nach dem Stichtag liegt, früheste Anreise zuerst (UC22, Schritt 2).
    // Spring liest den Namen so:
    //   StatusAnd...                    → status = ?
    //   AnreiseLessThanEqual            → anreise <= ?
    //   AbreiseAfter                    → abreise > ?
    //   OrderByAnreiseAsc               → nach Anreise sortiert, früheste zuerst
    // Aufruf für den Check-in: (GEBUCHT, heute, heute)
    //   → heute anreisende UND verspätete Gäste, deren Aufenthalt noch nicht vorbei ist.
    List<Buchung> findByStatusAndAnreiseLessThanEqualAndAbreiseAfterOrderByAnreiseAsc(
            Buchungsstatus status, LocalDate anreiseBis, LocalDate abreiseNach);

    // Gibt es für den Gast schon eine Buchung mit dieser Anreise (egal mit welchem Status)?
    // Gebraucht von den Testdaten, damit pro Tag nichts doppelt angelegt wird.
    boolean existsByGastAndAnreise(Gast gast, LocalDate anreise);

    // Buchungen mit einem Status, deren Anreise zwischen zwei Tagen liegt (beide Tage zählen mit),
    // früheste zuerst. Für die Vorschau "Demnächst" auf der Check-in-Seite.
    List<Buchung> findByStatusAndAnreiseBetweenOrderByAnreiseAsc(
            Buchungsstatus status, LocalDate von, LocalDate bis);
}
