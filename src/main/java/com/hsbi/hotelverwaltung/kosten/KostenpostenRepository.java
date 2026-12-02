package com.hsbi.hotelverwaltung.kosten;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

// Datenbankzugriff auf Kostenposten. Gehört zu UC33 ErfasseKosten.
// Später liest auch die Statistik (UC31) hier die Kosten aus.
public interface KostenpostenRepository extends JpaRepository<Kostenposten, Integer> {

    // Alle Kostenposten, die neuesten zuerst.
    // Spring Data baut die Abfrage aus dem Namen: OrderByKostenNrDesc = nach Nummer absteigend.
    List<Kostenposten> findAllByOrderByKostenNrDesc();

    // Gibt es schon einen Kostenposten, der sich mit dem Zeitraum überschneidet?
    // Überschneidung heißt: Der alte beginnt spätestens am neuen "bis" UND endet frühestens am neuen "von".
    // Spring Data baut die Abfrage aus dem Namen (LessThanEqual = <=, GreaterThanEqual = >=).
    // Bekommt: "bis" und "von" des neuen Zeitraums (in dieser Reihenfolge, wie im Namen).
    // Gibt zurück: true, wenn es schon so einen Kostenposten gibt.
    boolean existsByZeitraumVonLessThanEqualAndZeitraumBisGreaterThanEqual(LocalDate bis, LocalDate von);

    // Alle Kostenposten, die ganz im Zeitraum liegen: Anfang >= von UND Ende <= bis.
    // Für die Statistik (UC31). Bekommt: von und bis. Gibt zurück: die passenden Posten.
    List<Kostenposten> findByZeitraumVonGreaterThanEqualAndZeitraumBisLessThanEqual(LocalDate von, LocalDate bis);
}
