// Fynn
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.buchung.Preisaufstellung;
import com.hsbi.hotelverwaltung.buchung.Preisaufstellung.Nachtpreis;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

// Zeigt den Preis eines Aufenthalts an (UC05 BerechnePreis), für UC08 und UC09.
//   Standardfall: Nächte, Nachtpreis und Gesamtpreis.
//   UC05 E1: Ändert sich der Preis im Zeitraum, steht jede Nacht mit ihrem Preis in einer Tabelle.
class PreisaufstellungAnzeige extends VerticalLayout {

    // Bekommt: die Preisaufstellung aus BucheZimmerAlsMitarbeiter oder AendereBuchung.
    PreisaufstellungAnzeige(Preisaufstellung preise) {
        setPadding(false);
        setSpacing(false);

        if (preise.preisAendertSich()) {
            // UC05 E1: jede Nacht einzeln
            add(new Paragraph("Im Zeitraum gilt ein neuer Preis. Jede Nacht wird mit ihrem Preis berechnet:"));

            Grid<Nachtpreis> naechte = new Grid<>();
            naechte.addColumn(nacht -> "Nacht vom " + Anzeige.datum(nacht.nacht())
                    + " auf den " + Anzeige.datum(nacht.nacht().plusDays(1))).setHeader("Nacht").setAutoWidth(true);
            naechte.addColumn(nacht -> Anzeige.preis(nacht.preis())).setHeader("Preis").setAutoWidth(true);
            naechte.setItems(preise.naechte());
            naechte.addThemeVariants(GridVariant.ROW_STRIPES);
            naechte.setAllRowsVisible(true);
            naechte.setWidth("28rem");
            add(naechte);
        } else {
            // Standardfall: ein Preis für alle Nächte
            add(new Paragraph(preise.anzahlNaechte() + " Nächte × "
                    + Anzeige.preis(preise.naechte().getFirst().preis())));
        }

        Paragraph gesamt = new Paragraph("Gesamtpreis: " + Anzeige.preis(preise.gesamtpreis()));
        gesamt.getStyle().set("font-weight", "bold");
        add(gesamt);
    }
}