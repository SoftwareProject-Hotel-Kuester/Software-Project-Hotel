package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

// Abfragen auf die gemeinsame Buchungs-Tabelle für den Check-out (UC23).
// Eigenes Repository wie beim Check-in, damit das gemeinsame domain.BuchungRepository unverändert bleibt.
public interface CheckoutRepository extends JpaRepository<Buchung, Integer> {

    // Alle Buchungen mit einem Status, früheste Abreise zuerst (UC23, Schritt 2).
    // Aufruf für den Check-out: (EINGECHECKT) → alle Gäste, die gerade im Hotel sind.
    // Überfällige stehen dadurch oben, dann die heutigen, dann die späteren Abreisen.
    List<Buchung> findByStatusOrderByAbreiseAsc(Buchungsstatus status);

    // Ist außer dieser Buchung noch ein anderer Gast mit diesem Status im Zimmer?
    // Spring liest den Namen so: zimmer = ? UND status = ? UND buchungsNr <> ?
    // Wird gebraucht, damit ein Zimmer nur freigegeben wird, wenn wirklich niemand mehr darin wohnt.
    boolean existsByZimmerAndStatusAndBuchungsNrNot(Zimmer zimmer, Buchungsstatus status, Integer buchungsNr);

    // Gibt es für den Gast schon eine Buchung mit dieser Abreise (egal mit welchem Status)?
    // Gebraucht von den Testdaten, damit pro Tag nichts doppelt angelegt wird.
    boolean existsByGastAndAbreise(Gast gast, LocalDate abreise);
}
