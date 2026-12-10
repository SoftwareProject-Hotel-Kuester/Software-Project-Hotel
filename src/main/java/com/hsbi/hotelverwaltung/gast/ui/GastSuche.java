package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.List;
import java.util.function.Consumer;

// Gastsuche als eigener Baustein: ein Suchfeld und die Treffer als Karten.
// Gehört zu UC12 BearbeiteGastprofil und UC13 ZeigeAufenthaltshistorie (jeweils Schritte 1 bis 3).
//
// Warum eine eigene Klasse? Beide Use Cases beginnen mit derselben Suche.
// So steht sie nur an EINER Stelle (wie GastFormular für die Eingabefelder).
//
// Wie beim Check-in gibt es keinen "Suchen"-Knopf: gesucht wird, sobald man kurz aufhört zu tippen.
// Jede Trefferkarte hat einen eigenen Knopf (z. B. "Bearbeiten" oder "Aufenthalte").
// Die Suche entscheidet nicht selbst, was nach der Auswahl passiert:
// Das gibt ihr die Seite über "beiAuswahl" mit (wie beim DublettenDialog).
public class GastSuche extends VerticalLayout {

    // Der Service mit der eigentlichen Suche (sucheGaeste aus UC12).
    private final GastService gastService;
    // Beschriftung des Knopfs auf jeder Karte und was beim Klick passiert.
    private final String knopfText;
    private final Consumer<Gast> beiAuswahl;

    private final TextField suchfeld = new TextField();
    private final Span trefferTitel = Anzeigebausteine.abschnittstitel("");
    private final VerticalLayout treffer = new VerticalLayout();

    // Was bei jeder neuen Suche zusätzlich passieren soll (z. B. alte Ergebnisse ausblenden).
    // Standard: nichts. Die Seite kann es mit beiNeuerSuche(...) festlegen.
    private Runnable beiNeuerSuche = () -> { };

    // Konstruktor: baut Suchfeld und Trefferbereich auf.
    // Bekommt:
    //   gastService – für die Suche
    //   knopfText   – Beschriftung des Knopfs auf jeder Trefferkarte, z. B. "Bearbeiten"
    //   beiAuswahl  – was passieren soll, wenn der Knopf geklickt wird
    //                 (Consumer<Gast> = "eine Methode, die einen Gast bekommt")
    // Gibt nichts zurück.
    public GastSuche(GastService gastService, String knopfText, Consumer<Gast> beiAuswahl) {
        this.gastService = gastService;
        this.knopfText = knopfText;
        this.beiAuswahl = beiAuswahl;

        suchfeld.setPlaceholder("Name, Gastnummer oder E-Mail suchen …");
        suchfeld.setPrefixComponent(VaadinIcon.SEARCH.create());
        suchfeld.setClearButtonVisible(true);
        suchfeld.setWidthFull();
        // LAZY: sucht erst, wenn man kurz aufhört zu tippen.
        suchfeld.setValueChangeMode(ValueChangeMode.LAZY);
        suchfeld.addValueChangeListener(event -> suchen());

        treffer.setPadding(false);
        // Erst anzeigen, wenn etwas gesucht wird.
        trefferTitel.setVisible(false);
        treffer.setVisible(false);

        setPadding(false);
        add(suchfeld, trefferTitel, treffer);
    }

    // Legt fest, was bei jeder neuen Suche passieren soll, z. B. den zuletzt gezeigten Gast ausblenden.
    // Bekommt: die Aktion (Runnable = Methode ohne Parameter). Gibt nichts zurück.
    public void beiNeuerSuche(Runnable aktion) {
        this.beiNeuerSuche = aktion;
    }

    // Ist das Suchfeld leer? Dann kann die Seite stattdessen etwas anderes zeigen (z. B. "Zuletzt geändert").
    public boolean istLeer() {
        return suchfeld.getValue().isBlank();
    }

    // Setzt die Suche auf den Anfang zurück: Suchfeld leer, keine Treffer.
    // Der Cursor steht danach im Suchfeld.
    // Bekommt nichts. Gibt nichts zurück.
    public void zuruecksetzen() {
        suchfeld.clear();
        treffer.removeAll();
        trefferTitel.setVisible(false);
        treffer.setVisible(false);
        suchfeld.focus();
    }

    // Wird nach jeder Eingabe aufgerufen (Schritt 3). Leeres Feld → keine Treffer anzeigen.
    // Bekommt nichts. Gibt nichts zurück.
    private void suchen() {
        // Der Seite Bescheid geben, dass neu gesucht wurde (z. B. alten Gast ausblenden).
        beiNeuerSuche.run();
        treffer.removeAll();
        if (istLeer()) {
            trefferTitel.setVisible(false);
            treffer.setVisible(false);
            return;
        }

        List<Gast> gefunden = gastService.sucheGaeste(suchfeld.getValue());
        trefferTitel.setText("Suchergebnis (" + gefunden.size() + ")");
        if (gefunden.isEmpty()) {
            Paragraph keiner = new Paragraph("Kein Gast gefunden.");
            keiner.addClassName("nebentext");
            treffer.add(keiner);
        }
        for (Gast gast : gefunden) {
            treffer.add(gastKarte(gast, null, null, knopfText, () -> beiAuswahl.accept(gast)));
        }
        trefferTitel.setVisible(true);
        treffer.setVisible(true);
    }

    // Eine Karte für einen Gast, gleich aufgebaut wie die Karten beim Check-in:
    //   Name + Details | (Datumsblock) | Ort/Land | Konto-Badge | Knopf
    // Wird auch von "Gästeprofil bearbeiten" für die Liste "Zuletzt geändert" benutzt.
    // Bekommt: den Gast, die Detailzeile (null = Gastnummer und E-Mail), einen Datumsblock (darf null sein),
    // den Knopftext und was beim Klick passiert. Gibt zurück: die Karte.
    static Card gastKarte(Gast gast, String details, Component datum, String knopfText, Runnable beiKlick) {
        String detailzeile = details != null ? details : "Gastnr. " + gast.getGastNr() + " · " + gast.getEmail();
        Component ort = gast.getAdresse() == null
                ? Anzeigebausteine.zweizeilig("–", "", "10em")
                : Anzeigebausteine.zweizeilig(gast.getAdresse().getOrt(),
                        gast.getAdresse().getLand() == null ? "" : gast.getAdresse().getLand(), "10em");
        Component konto = gast.isHatKonto()
                ? Anzeigebausteine.status("Konto", Anzeigebausteine.BLAU)
                : Anzeigebausteine.status("ohne Konto", Anzeigebausteine.NEUTRAL);
        Button knopf = new Button(knopfText, VaadinIcon.ARROW_RIGHT.create(), event -> beiKlick.run());
        knopf.setIconAfterText(true);
        return Anzeigebausteine.karte(gast.getVollerName(), detailzeile, datum, ort, konto, knopf);
    }
}
