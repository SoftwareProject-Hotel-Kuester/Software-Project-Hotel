// Simon
package com.hsbi.hotelverwaltung.design;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Footer;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;

// Fußzeile unter jeder Seite der Hotel-Website (Design "Schlosspark").
// Zeigt Hotel, Adresse und Kontakt, dazu den Hinweis auf die Fotografen.
// Der Hinweis ist Pflicht, weil die Fotos der Sparrenburg unter der Lizenz CC BY-SA stehen.
public class Fusszeile extends Footer {

    // Baut die Fußzeile aus drei Spalten und der Zeile mit dem Bildnachweis.
    public Fusszeile() {
        addClassName("fusszeile");
        add(spalte("Hotel Sparrenhof", "Schlosshotel unter der Sparrenburg", "Ein Haus mit Geschichte, modern gedacht."),
                spalte("Adresse", "Am Sparrenberg 1", "33602 Bielefeld (Beispieladresse)"),
                spalte("Kontakt", "0521 123 45-0", "info@sparrenhof.test"));

        Paragraph bildnachweis = new Paragraph(
                "Fotos Sparrenburg: Ub12vow und GZagatta, Wikimedia Commons, Lizenz CC BY-SA");
        bildnachweis.addClassName("bildnachweis");
        add(bildnachweis);
    }

    // Eine Spalte mit Überschrift und zwei Zeilen Text.
    // Bekommt: die Überschrift und die beiden Zeilen. Gibt die fertige Spalte zurück.
    private Div spalte(String titel, String zeile1, String zeile2) {
        return new Div(new H4(titel), new Paragraph(zeile1), new Paragraph(zeile2));
    }
}
