package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
