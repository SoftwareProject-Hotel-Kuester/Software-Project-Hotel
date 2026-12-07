package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

// Popup zum Bestätigen des Check-ins. Gehört zu UC22, Schritt 3 bis 5.
// Zeigt Gästedaten, Buchung und ob das Zimmer bereit ist.
//   - Zimmer bereit       → Knopf "Gästedaten stimmen – einchecken"
//   - Zimmer nicht bereit → Hinweis und Knopf "Ersatzzimmer wählen" (E1)
// Wie die anderen Dialoge entscheidet er nichts selbst: Was beim Klick passiert, gibt die View mit.
class CheckinDialog extends Dialog {

    // Bekommt:
    //   buchung        – die Buchung des Gastes
    //   bezugsfertig   – ob das gebuchte Zimmer sofort bezogen werden kann
    //   grund          – warum nicht (z. B. "noch nicht gereinigt"), sonst ""
    //   beiEinchecken  – Check-in ins gebuchte Zimmer
    //   beiErsatz      – Ersatzzimmer anbieten (E1)
    CheckinDialog(Buchung buchung, boolean bezugsfertig, String grund,
                  Runnable beiEinchecken, Runnable beiErsatz) {
        Gast gast = buchung.getGast();
        setHeaderTitle("Check-in · " + gast.getVollerName());
        setWidth("min(34rem, 95vw)");

        // Gästedaten zum Abgleichen (Schritt 3: "bestätigt, dass die Gästedaten stimmen").
        Div daten = new Div();
        daten.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "max-content 1fr")
                .set("column-gap", "1.5rem")
                .set("row-gap", "0.35rem")
                .set("background-color", "#eef1f5")
                .set("border-radius", "8px")
                .set("padding", "0.75rem 1rem");
        zeile(daten, "Gastnummer", String.valueOf(gast.getGastNr()));
        zeile(daten, "Geburtsdatum", gast.getGeburtsdatum() == null ? "–" : gast.getGeburtsdatum().format(CheckinView.DATUM));
        zeile(daten, "E-Mail", gast.getEmail());
        zeile(daten, "Anschrift", gast.getAdresse() == null ? "–" : gast.getAdresse().alsText());
        zeile(daten, "Buchung", "Nr. " + buchung.getBuchungsNr() + ", "
                + buchung.getAnreise().format(CheckinView.DATUM) + " bis " + buchung.getAbreise().format(CheckinView.DATUM));
        zeile(daten, "Zimmer", buchung.getZimmer().getKurzbeschreibung());
        add(daten);

        Button abbrechen = new Button("Abbrechen", event -> close());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);

        if (bezugsfertig) {
            add(new Paragraph("Bitte die Daten mit dem Gast abgleichen."));
            Button einchecken = new Button("Gästedaten stimmen – einchecken", event -> {
                close();
                beiEinchecken.run();
            });
            einchecken.addThemeVariants(ButtonVariant.PRIMARY);
            getFooter().add(abbrechen, einchecken);
        } else {
            // E1: Das gebuchte Zimmer kann nicht bezogen werden.
            Paragraph hinweis = new Paragraph("Zimmer " + buchung.getZimmer().getZimmerNr()
                    + " ist " + grund + ". Bitte ein Ersatzzimmer derselben Kategorie wählen oder abbrechen.");
            hinweis.getStyle().set("color", "#a35200");
            add(hinweis);
            Button ersatz = new Button("Ersatzzimmer wählen", event -> {
                close();
                beiErsatz.run();
            });
            ersatz.addThemeVariants(ButtonVariant.PRIMARY);
            getFooter().add(abbrechen, ersatz);
        }
    }

    // Eine Zeile "Bezeichnung (grau) – Wert" im Datenkasten.
    private void zeile(Div kasten, String bezeichnung, String wert) {
        Span titel = new Span(bezeichnung);
        titel.getStyle().set("color", "#5f6b7a");
        kasten.add(titel, new Span(wert));
    }
}
