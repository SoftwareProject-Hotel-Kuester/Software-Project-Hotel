// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.dom.Element;

import java.util.List;
import java.util.Locale;

// Autor: DogaHSBI (Lukas Pohlmann)
// Interaktives Diagramm der Statistik-Seite (UC31, Schritt 5) mit der JavaScript-Bibliothek Chart.js.
// Das Zeichnen steht in src/main/frontend/statistik-diagramm.js, die Farben in styles.css.
// Das PDF (UC32) nutzt weiterhin StatistikDiagramm (JFreeChart).
@NpmPackage(value = "chart.js", version = "4.4.9")
@JsModule("./statistik-diagramm.js")
public class StatistikDiagrammAnsicht extends Div {

    // Balken oder Linie.
    public enum Darstellung {
        BALKEN("Balken", "bar"), LINIE("Linie", "line");

        private final String bezeichnung;
        private final String chartTyp;

        Darstellung(String bezeichnung, String chartTyp) {
            this.bezeichnung = bezeichnung;
            this.chartTyp = chartTyp;
        }

        public String getBezeichnung() {
            return bezeichnung;
        }
    }

    public StatistikDiagrammAnsicht(Statistik statistik, Darstellung darstellung) {
        addClassName("diagramm");

        Element zeichenfeld = new Element("canvas");
        zeichenfeld.setAttribute("role", "img");
        zeichenfeld.setAttribute("aria-label", "Diagramm " + statistik.art().getBezeichnung()
                + ", die Werte stehen in der Tabelle darunter");
        getElement().appendChild(zeichenfeld);

        List<Statistik.Zeile> zeilen = statistik.zeilen();
        String beschriftungen = String.join("\n", zeilen.stream().map(Statistik.Zeile::zeitraum).toList());
        // Zahlen immer mit Punkt, sonst liest JavaScript sie falsch.
        String werte = String.join(",", zeilen.stream()
                .map(zeile -> String.format(Locale.ROOT, "%.2f", statistik.diagrammWert(zeile))).toList());

        zeichenfeld.executeJs("window.sparrenhofDiagramm(this, $0, $1, $2, $3, $4)",
                darstellung.chartTyp, statistik.diagrammSpalte().einheit().name(),
                statistik.diagrammSpalte().titel(), beschriftungen, werte);
    }
}
