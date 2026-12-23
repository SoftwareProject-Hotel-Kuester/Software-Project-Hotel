// Ben
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.List;

// Gemeinsamer Aufbau der Seiten "Gästeprofil bearbeiten" (UC12) und "Aufenthaltshistorie" (UC13).
// Beide beginnen mit derselben Suche und sehen gleich aus:
//   Kopf: kleine goldene Überschrift "GÄSTE", Titel, kurze Anleitung
//   Listenansicht:
//     Kennzahlen
//     Gastsuche mit Trefferkarten (Schritte 1 bis 3, Baustein GastSuche)
//     Startliste (nur bei leerer Suche), damit die Seite nie leer ist
//   Detailbereich, statt der Listenansicht, sobald ein Gast gewählt ist:
//     "← Zurück zur Liste", Name als Überschrift, Gastnummer und Konto grau darunter,
//     darunter der Inhalt der jeweiligen Seite (Formular bzw. Profil und Aufenthalte)
//
// "abstract": Von dieser Klasse selbst gibt es kein Objekt. Die beiden Seiten erben den Aufbau
// und legen nur fest, was bei der Auswahl eines Gastes passiert (gastAuswaehlen).
abstract class GastSeite extends VerticalLayout {

    // Die Suche ist für die Unterklassen sichtbar, z. B. zum Zurücksetzen nach dem Speichern.
    protected final GastSuche gastSuche;

    private final VerticalLayout listenansicht = new VerticalLayout();
    private final HorizontalLayout kennzahlen = new HorizontalLayout();
    private final VerticalLayout startliste = new VerticalLayout();
    private final VerticalLayout detailbereich = new VerticalLayout();
    private final H3 ueberschrift = new H3();
    private final Span unterzeile = new Span();

    // Baut Kopf, Listenansicht und (versteckten) Detailbereich auf.
    // Bekommt: den GastService (für die Suche), Titel, Anleitung und die Beschriftung der Knöpfe auf den Trefferkarten.
    GastSeite(GastService gastService, String titel, String anleitung, String knopfText) {
        // Die Suche meldet den gewählten Gast an gastAuswaehlen().
        gastSuche = new GastSuche(gastService, knopfText, gast -> gastAuswaehlen(gast));
        // Bei leerer Suche die Startliste zeigen, sonst nur die Treffer.
        gastSuche.beiNeuerSuche(() -> startliste.setVisible(gastSuche.istLeer()));

        startliste.setPadding(false);
        listenansicht.setPadding(false);
        listenansicht.add(kennzahlen, gastSuche, startliste);

        Button zurueck = new Button("Zurück zur Liste", VaadinIcon.ARROW_LEFT.create(), event -> zurueckZurListe());
        zurueck.addThemeVariants(ButtonVariant.TERTIARY);
        ueberschrift.getStyle().set("margin", "0");
        unterzeile.addClassName("nebentext");
        detailbereich.add(zurueck, Anzeigebausteine.eng(ueberschrift, unterzeile));
        detailbereich.setPadding(false);
        detailbereich.setVisible(false);

        add(Anzeigebausteine.seitenkopf("Gäste", new H2(titel), anleitung), listenansicht, detailbereich);
    }

    // Was passieren soll, wenn bei einem Gast der Knopf geklickt wird.
    protected abstract void gastAuswaehlen(Gast gast);

    // Für die Unterklassen: Inhalt unter dem Namen im Detailbereich (z. B. das Formular).
    protected final void detailInhalt(Component... inhalt) {
        detailbereich.add(inhalt);
    }

    // Für die Unterklassen: Kennzahlen oberhalb der Suche ersetzen.
    protected final void zeigeKennzahlen(Card... karten) {
        Anzeigebausteine.zeigeKennzahlen(kennzahlen, karten);
    }

    // Für die Unterklassen: Startliste mit Titel und Karten füllen (oder Hinweis, wenn sie leer ist).
    protected final void zeigeStartliste(String titel, String leerText, List<Card> karten) {
        startliste.removeAll();
        startliste.add(Anzeigebausteine.abschnittstitel(titel));
        if (karten.isEmpty()) {
            startliste.add(Anzeigebausteine.nebentext(leerText));
        }
        startliste.add(karten.toArray(new Card[0]));
        startliste.setVisible(gastSuche.istLeer());
    }

    // Für die Unterklassen: Name und Gastnummer des gewählten Gastes zeigen und zum Detailbereich wechseln.
    protected final void zeigeDetail(Gast gast) {
        ueberschrift.setText(gast.getVollerName());
        unterzeile.setText("Gastnummer " + gast.getGastNr() + " · "
                + (gast.isHatKonto() ? "mit Konto im Gästeportal" : "ohne Konto im Gästeportal"));
        listenansicht.setVisible(false);
        detailbereich.setVisible(true);
    }

    // "Zurück zur Liste": Detailbereich schließen, nichts speichern.
    protected final void zurueckZurListe() {
        detailbereich.setVisible(false);
        listenansicht.setVisible(true);
    }
}
