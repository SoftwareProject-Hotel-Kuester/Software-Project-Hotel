// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.preis.Preis;
import com.hsbi.hotelverwaltung.preis.PreisService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Preis eines Aufenthalts, aufgeteilt nach Nächten (UC05 BerechnePreis, für UC08 und UC09).
// Die Maske zeigt damit den Gesamtpreis und bei einem Preiswechsel jede Nacht einzeln (UC05 E1).
//
// record: Java erzeugt Konstruktor, Getter (naechte(), gesamtpreis()), equals und toString selbst.
// Die Werte können nach dem Erzeugen nicht mehr geändert werden.
public record Preisaufstellung(List<Nachtpreis> naechte, BigDecimal gesamtpreis) {

    // Eine einzelne Nacht mit dem Preis, der an diesem Tag gilt.
    // Eine Nacht heißt nach ihrem Anreisetag: Anreise 05.01., Abreise 07.01. = Nächte 05.01. und 06.01.
    public record Nachtpreis(LocalDate nacht, BigDecimal preis) {
    }

    // Kompakter Konstruktor: Die Liste wird kopiert, damit sie später niemand von außen ändert.
    public Preisaufstellung {
        naechte = List.copyOf(naechte);
    }

    // Berechnet den Preis für ein Zimmer und einen Zeitraum über den PreisService (UC03/UC05).
    // - Gesamtpreis: preisService.berechnePreis(...). Der Service prüft auch die Daten
    //   und wirft bei fehlendem Preis eine IllegalArgumentException mit fertiger Meldung (UC05 E2).
    //   Dann darf nicht gebucht werden, deshalb wird die Ausnahme einfach weitergereicht.
    // - Aufstellung: preisService.preisAmTag(...) für jede Nacht (UC05 E1).
    // Bekommt: den PreisService, das Zimmer, Anreise und Abreise.
    // Gibt zurück: die Aufstellung mit allen Nächten und dem Gesamtpreis.
    public static Preisaufstellung berechne(PreisService preisService, Zimmer zimmer,
                                            LocalDate anreise, LocalDate abreise) {
        // Zuerst der Gesamtpreis: Er prüft Zeitraum und Preise, bevor die Aufstellung gebaut wird.
        BigDecimal gesamtpreis = preisService.berechnePreis(zimmer, anreise, abreise);

        List<Nachtpreis> naechte = new ArrayList<>();
        for (LocalDate nacht = anreise; nacht.isBefore(abreise); nacht = nacht.plusDays(1)) {
            Preis preis = preisService.preisAmTag(zimmer.getZimmerklasse(), zimmer.getBelegungsart(), nacht);
            naechte.add(new Nachtpreis(nacht, preis.getNachtpreis()));
        }
        return new Preisaufstellung(naechte, gesamtpreis);
    }

    // Ändert sich der Nachtpreis innerhalb des Aufenthalts (UC05 E1)?
    // Gibt zurück: true, wenn nicht alle Nächte gleich viel kosten.
    // Dann zeigt die Maske jede Nacht einzeln, sonst reicht "Nächte × Nachtpreis".
    public boolean preisAendertSich() {
        BigDecimal erster = naechte.getFirst().preis();
        for (Nachtpreis nacht : naechte) {
            // compareTo statt equals: Bei BigDecimal wäre 100.0 nicht equals 100.00.
            if (nacht.preis().compareTo(erster) != 0) {
                return true;
            }
        }
        return false;
    }

    // Anzahl der Nächte für die Zusammenfassung.
    public int anzahlNaechte() {
        return naechte.size();
    }
}