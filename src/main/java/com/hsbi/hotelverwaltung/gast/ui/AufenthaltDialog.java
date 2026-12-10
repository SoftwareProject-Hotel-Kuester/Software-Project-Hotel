package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

// Popup mit den Details eines Aufenthalts. Gehört zu UC13 ZeigeAufenthaltshistorie, Schritt 6.
// Zeigt Zimmer, Zeitraum, Nächte, Gesamtpreis und Status. Nur lesen, keine Änderungen.
class AufenthaltDialog extends Dialog {

    // Konstruktor: baut das Popup auf.
    // Bekommt: die angeklickte Buchung. Gibt nichts zurück.
    AufenthaltDialog(Buchung buchung) {
        setHeaderTitle("Aufenthalt · Buchung " + buchung.getBuchungsNr());
        setWidth("min(28rem, 95vw)");

        // Zwei Spalten "Bezeichnung – Wert" mit der Klasse "datenliste" aus styles.css.
        Div daten = new Div();
        daten.addClassName("datenliste");
        zeile(daten, "Zimmer", buchung.getZimmer().getKurzbeschreibung());
        zeile(daten, "Etage", String.valueOf(buchung.getZimmer().getEtage()));
        zeile(daten, "Zeitraum", Anzeigeformat.datum(buchung.getAnreise())
                + " bis " + Anzeigeformat.datum(buchung.getAbreise()));
        zeile(daten, "Nächte", String.valueOf(buchung.anzahlNaechte()));
        zeile(daten, "Gesamtpreis", Anzeigeformat.preis(buchung.getGesamtpreis()));
        zeile(daten, "Status", buchung.getStatus().getBezeichnung());
        zeile(daten, "Gebucht am", Anzeigeformat.datum(buchung.getErstelltAm()));
        add(daten);

        Button schliessen = new Button("Schließen", event -> close());
        schliessen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(schliessen);
    }

    // Fügt eine Zeile hinzu: Bezeichnung (grau) links, Wert rechts.
    // Bekommt: die Datenliste, Bezeichnung und Wert. Gibt nichts zurück.
    private void zeile(Div daten, String bezeichnung, String wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        daten.add(titel, new Span(wert));
    }
}
