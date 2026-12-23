// Simon
package com.hsbi.hotelverwaltung.design;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

// Leiste "1 Zeitraum · 2 Zimmer wählen · 3 Ihre Daten · 4 Bestätigen" über den Seiten zum Buchen.
// Gehört zum Design "Schlosspark" und zeigt nur an, in welchem Schritt der Gast gerade ist (UC16, UC17).
// Die Seiten selbst bleiben unverändert, sie setzen die Leiste nur oben ein.
public class Schrittleiste extends Div {

    private static final String[] SCHRITTE = {"Zeitraum", "Zimmer wählen", "Ihre Daten", "Bestätigen"};

    // Baut die Leiste. Erledigte Schritte bekommen einen Haken, der aktuelle wird hervorgehoben.
    // Bekommt: den aktuellen Schritt von 1 bis 4.
    public Schrittleiste(int aktuellerSchritt) {
        addClassName("schrittleiste");
        for (int i = 0; i < SCHRITTE.length; i++) {
            int nummer = i + 1;
            Span schritt = new Span(nummer + "   " + SCHRITTE[i]);
            if (nummer < aktuellerSchritt) {
                schritt.setText("✓   " + SCHRITTE[i]);
                schritt.addClassName("fertig");
            } else if (nummer == aktuellerSchritt) {
                schritt.addClassName("aktiv");
            }
            add(schritt);
        }
    }
}
