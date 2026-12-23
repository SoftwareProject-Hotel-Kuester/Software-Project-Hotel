// Leonard und Lukas
package com.hsbi.hotelverwaltung.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

// Zugriff auf die Tabelle "buchung".
// Die Methoden schreiben wir nicht selbst, Spring baut sie aus ihrem Namen.
public interface BuchungRepository extends JpaRepository<Buchung, Integer> {

    // Alle Buchungen eines Gastes (UC13, UC18).
    List<Buchung> findByGast(Gast gast);

    // Alle Buchungen eines Zimmers, egal welcher Status (UC02: Darf das Zimmer gelöscht werden?).
    List<Buchung> findByZimmer(Zimmer zimmer);

    // Gibt es für das Zimmer schon eine Buchung im gewünschten Zeitraum (UC04)?
    // Zwei Zeiträume überschneiden sich, wenn die vorhandene Anreise vor der gewünschten
    // Abreise liegt UND die vorhandene Abreise nach der gewünschten Anreise.
    // Reist ein Gast am selben Tag ab, an dem der nächste anreist, ist das kein Problem.
    // status: nur Buchungen mit diesen Status zählen (z. B. keine stornierten)
    // bis = gewünschte Abreise, von = gewünschte Anreise
    boolean existsByZimmerAndStatusInAndAnreiseBeforeAndAbreiseAfter(
            Zimmer zimmer, Collection<Buchungsstatus> status, LocalDate bis, LocalDate von);

    // Alle Buchungen mit diesen Status, die in den Zeitraum von (inklusive) bis bis (exklusive) fallen (UC06).
    // Gast und Zimmer werden gleich mitgeladen, damit nicht für jede Buchung
    // eine extra Abfrage nötig ist.
    @Query("select b from Buchung b join fetch b.gast join fetch b.zimmer "
            + "where b.status in :status and b.anreise < :bis and b.abreise > :von")
    List<Buchung> findUeberschneidende(@Param("von") LocalDate von, @Param("bis") LocalDate bis,
                                       @Param("status") Collection<Buchungsstatus> status);
}
