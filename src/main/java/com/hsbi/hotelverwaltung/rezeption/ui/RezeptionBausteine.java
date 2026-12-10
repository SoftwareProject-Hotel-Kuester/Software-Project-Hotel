package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.card.Card;

// Bausteine nur für Check-in (UC22) und Check-out (UC23): die Gästekarte einer Buchung und die Suche.
// Die allgemeinen Teile (Karte, Badge, Datumsblock, Kennzahl) stehen in Anzeigebausteine,
// damit auch die Gäste-Seiten (UC12, UC13) genauso aussehen.
final class RezeptionBausteine {

    // Nur statische Hilfsmethoden, deshalb kein Objekt nötig.
    private RezeptionBausteine() {
    }

    // Eine Gästekarte für eine Buchung: links Name und Details, daneben das wichtige Datum,
    // dann Zimmer, Status und Knopf.
    // Bekommt: die Buchung, die Detailzeile, den Datumsblock, den Status
    // und den Knopf (darf null sein, z. B. in der Vorschau).
    // Gibt zurück: die fertige Karte.
    static Card gastKarte(Buchung buchung, String details, Component datum, Component status, Component knopf) {
        // Zimmer: Nummer oben, Kategorie klein darunter.
        Component zimmer = Anzeigebausteine.zweizeilig("Zimmer " + buchung.getZimmer().getZimmerNr(),
                buchung.getZimmer().getZimmerklasse().getBezeichnung() + ", "
                        + buchung.getZimmer().getBelegungsart().getBezeichnung(), "13em");
        return Anzeigebausteine.karte(buchung.getGast().getVollerName(), details, datum, zimmer, status, knopf);
    }

    // Suche nach Gast, Zimmer und Buchungsnummer.
    // Leerer Suchbegriff → alles passt. Sonst muss der Begriff im Namen, in der
    // Zimmernummer oder in der Buchungsnummer vorkommen (Groß-/Kleinschreibung egal).
    // Bekommt: die Buchung und den Suchbegriff. Gibt zurück: true, wenn sie angezeigt werden soll.
    static boolean passtZurSuche(Buchung buchung, String suchbegriff) {
        String begriff = suchbegriff == null ? "" : suchbegriff.trim().toLowerCase();
        if (begriff.isEmpty()) {
            return true;
        }
        return buchung.getGast().getVollerName().toLowerCase().contains(begriff)
                || String.valueOf(buchung.getZimmer().getZimmerNr()).contains(begriff)
                || String.valueOf(buchung.getBuchungsNr()).contains(begriff);
    }
}
