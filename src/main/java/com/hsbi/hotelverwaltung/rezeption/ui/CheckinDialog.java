// Ben
package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;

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
        // Zwei Spalten "Bezeichnung – Wert" mit der Klasse "datenliste" aus styles.css (DESIGN.md).
        add(Anzeigebausteine.datenliste(
                "Gastnummer", String.valueOf(gast.getGastNr()),
                "Geburtsdatum", Anzeigebausteine.datum(gast.getGeburtsdatum()),
                "E-Mail", gast.getEmail(),
                "Anschrift", gast.getAdresse() == null ? "–" : gast.getAdresse().alsText(),
                "Buchung", "Nr. " + buchung.getBuchungsNr() + ", " + Anzeigebausteine.datum(buchung.getAnreise())
                        + " bis " + Anzeigebausteine.datum(buchung.getAbreise()),
                "Zimmer", buchung.getZimmer().getKurzbeschreibung()));

        Button abbrechen = Anzeigebausteine.knopf("Abbrechen", ButtonVariant.TERTIARY, () -> close());
        if (bezugsfertig) {
            add(new Paragraph("Bitte die Daten mit dem Gast abgleichen."));
            getFooter().add(abbrechen, Anzeigebausteine.dialogKnopf(this, "Gästedaten stimmen – einchecken",
                    ButtonVariant.PRIMARY, beiEinchecken));
        } else {
            // E1: Das gebuchte Zimmer kann nicht bezogen werden.
            Paragraph hinweis = new Paragraph("Zimmer " + buchung.getZimmer().getZimmerNr()
                    + " ist " + grund + ". Bitte ein Ersatzzimmer derselben Kategorie wählen oder abbrechen.");
            hinweis.addClassName("warntext");
            add(hinweis);
            getFooter().add(abbrechen, Anzeigebausteine.dialogKnopf(this, "Ersatzzimmer wählen", ButtonVariant.PRIMARY, beiErsatz));
        }
    }
}
