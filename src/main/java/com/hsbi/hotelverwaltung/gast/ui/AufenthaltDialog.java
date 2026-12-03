package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;

// Popup mit den Details eines Aufenthalts. Gehört zu UC13 ZeigeAufenthaltshistorie, Schritt 6.
// Zeigt Zimmer, Zeitraum, Nächte, Gesamtpreis und Status. Nur lesen, keine Änderungen.
class AufenthaltDialog extends Dialog {

    // Konstruktor: baut das Popup auf.
    // Bekommt: die angeklickte Buchung. Gibt nichts zurück.
    AufenthaltDialog(Buchung buchung) {
        setHeaderTitle("Aufenthalt · Buchung " + buchung.getBuchungsNr());
        setWidth("min(28rem, 95vw)");

        add(zeile("Zimmer", buchung.getZimmer().getKurzbeschreibung()));
        add(zeile("Etage", String.valueOf(buchung.getZimmer().getEtage())));
        add(zeile("Zeitraum", Anzeigeformat.datum(buchung.getAnreise())
                + " bis " + Anzeigeformat.datum(buchung.getAbreise())));
        add(zeile("Nächte", String.valueOf(buchung.anzahlNaechte())));
        add(zeile("Gesamtpreis", Anzeigeformat.preis(buchung.getGesamtpreis())));
        add(zeile("Status", buchung.getStatus().getBezeichnung()));
        add(zeile("Gebucht am", Anzeigeformat.datum(buchung.getErstelltAm())));

        Button schliessen = new Button("Schließen", event -> close());
        schliessen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(schliessen);
    }

    // Eine Zeile "Bezeichnung: Wert", die Bezeichnung fett.
    // Bekommt: Bezeichnung und Wert. Gibt zurück: die fertige Zeile.
    private Div zeile(String bezeichnung, String wert) {
        Div zeile = new Div();
        Div titel = new Div(bezeichnung + ":");
        titel.getStyle().set("font-weight", "600").set("min-width", "8rem");
        zeile.add(titel, new Div(wert));
        zeile.getStyle().set("display", "flex").set("gap", "0.5rem").set("padding", "0.15rem 0");
        return zeile;
    }
}
