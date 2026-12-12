package com.hsbi.hotelverwaltung.design;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Gemeinsamer Aufbau der Seiten vor der Anmeldung: Anmeldung, Registrierung und
 * Passwort festlegen. Alle zeigen das Foto der Sparrenburg als Hintergrund und den
 * Inhalt in einem hellen Kasten, darunter den Bildnachweis.
 *
 * Begriffe:
 * abstract: Von dieser Klasse selbst gibt es kein Objekt. Die Seiten erben den
 * Aufbau und rufen nur noch zeigeImKasten auf.
 * titelbild, bildnachweis: CSS-Klassen aus styles.css.
 * aura-surface-solid: fertige Klasse des Vaadin-Themes Aura für eine helle Fläche.
 */
public abstract class AnmeldeSeite extends VerticalLayout {

    // Höchstbreite des Kastens, z. B. "460px". null heißt: so breit wie der Inhalt.
    private String kastenMaxBreite;

    // Setzt Foto, Ausrichtung und Scrollen. Der Inhalt kommt erst mit zeigeImKasten.
    protected AnmeldeSeite() {
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        addClassName("titelbild");
        // Ist der Inhalt höher als der Bildschirm, scrollt die Seite und das Foto bleibt dahinter.
        getStyle().set("overflow", "auto");
    }

    // Legt eine Höchstbreite für den Kasten fest, damit lange Texte umbrechen.
    // Bekommt: die Breite als CSS-Angabe, z. B. "460px". Gibt nichts zurück.
    protected void setKastenMaxBreite(String breite) {
        this.kastenMaxBreite = breite;
    }

    // Ersetzt den Seiteninhalt durch einen hellen Kasten mit dem übergebenen Inhalt.
    // Kann mehrfach aufgerufen werden, z. B. um nach dem Absenden eine Bestätigung zu zeigen.
    // Bekommt: den Inhalt von oben nach unten. Gibt nichts zurück.
    protected void zeigeImKasten(Component... inhalt) {
        removeAll();
        VerticalLayout kasten = new VerticalLayout(inhalt);
        kasten.addClassName("aura-surface-solid");
        kasten.setAlignItems(Alignment.CENTER);
        kasten.setWidth(null);
        if (kastenMaxBreite != null) {
            kasten.setMaxWidth(kastenMaxBreite);
        }
        // "margin: auto" zentriert den Kasten senkrecht, solange er passt. Ist er höher als der
        // Bildschirm, beginnt er oben (bei justify-content "center" wäre der obere Rand abgeschnitten).
        kasten.getStyle().set("margin-block", "auto");

        // Die Lizenz des Fotos verlangt, dass der Fotograf genannt wird.
        Span bildnachweis = new Span("Foto: Ub12vow, Wikimedia Commons, CC BY-SA 3.0");
        bildnachweis.addClassName("bildnachweis");

        add(kasten, bildnachweis);
    }
}
