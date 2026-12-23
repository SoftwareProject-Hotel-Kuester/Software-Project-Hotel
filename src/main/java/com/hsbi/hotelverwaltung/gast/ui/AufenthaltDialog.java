// Ben
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;

// Popup mit den Details eines Aufenthalts. Gehört zu UC13 ZeigeAufenthaltshistorie, Schritt 6.
// Zeigt Zimmer, Zeitraum, Nächte, Gesamtpreis und Status. Nur lesen, keine Änderungen.
class AufenthaltDialog extends Dialog {

    // Konstruktor: baut das Popup auf.
    // Bekommt: die angeklickte Buchung. Gibt nichts zurück.
    AufenthaltDialog(Buchung buchung) {
        setHeaderTitle("Aufenthalt · Buchung " + buchung.getBuchungsNr());
        setWidth("min(28rem, 95vw)");

        // Zwei Spalten "Bezeichnung – Wert" mit der Klasse "datenliste" aus styles.css.
        add(Anzeigebausteine.datenliste(
                "Zimmer", buchung.getZimmer().getKurzbeschreibung(),
                "Etage", String.valueOf(buchung.getZimmer().getEtage()),
                "Zeitraum", Anzeigebausteine.datum(buchung.getAnreise()) + " bis " + Anzeigebausteine.datum(buchung.getAbreise()),
                "Nächte", String.valueOf(buchung.anzahlNaechte()),
                "Gesamtpreis", Anzeigebausteine.preis(buchung.getGesamtpreis()),
                "Status", buchung.getStatus().getBezeichnung(),
                "Gebucht am", Anzeigebausteine.datum(buchung.getErstelltAm())));

        getFooter().add(Anzeigebausteine.knopf("Schließen", ButtonVariant.PRIMARY, () -> close()));
    }
}
