package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;

import java.util.List;
import java.util.function.Consumer;

// Gastsuche als eigener Baustein: Suchfeld, Knopf "Suchen" und Trefferliste.
// Gehört zu UC12 BearbeiteGastprofil und UC13 ZeigeAufenthaltshistorie (jeweils Schritte 1 bis 3).
//
// Warum eine eigene Klasse? Beide Use Cases beginnen mit derselben Suche.
// So steht sie nur an EINER Stelle (wie GastFormular für die Eingabefelder).
//
// Die Suche entscheidet nicht selbst, was nach der Auswahl passiert:
// Das gibt ihr die Seite über "beiAuswahl" mit (wie beim DublettenDialog).
public class GastSuche extends VerticalLayout {

    // Der Service mit der eigentlichen Suche (sucheGaeste aus UC12).
    private final GastService gastService;

    private final TextField suchfeld = new TextField();
    private final Grid<Gast> trefferliste = new Grid<>();

    // Was bei jeder neuen Suche zusätzlich passieren soll (z. B. alte Ergebnisse ausblenden).
    // Standard: nichts. Die Seite kann es mit beiNeuerSuche(...) festlegen.
    private Runnable beiNeuerSuche = () -> { };

    // Konstruktor: baut Suchleiste und Trefferliste auf.
    // Bekommt:
    //   gastService – für die Suche
    //   beiAuswahl  – was passieren soll, wenn ein Gast angeklickt wird
    //                 (Consumer<Gast> = "eine Methode, die einen Gast bekommt")
    // Gibt nichts zurück.
    public GastSuche(GastService gastService, Consumer<Gast> beiAuswahl) {
        this.gastService = gastService;

        // ---------- Suchleiste ----------
        suchfeld.setLabel("Gast suchen");
        suchfeld.setPlaceholder("Name, E-Mail-Adresse oder Gastnummer");
        suchfeld.setWidth("24rem");

        Button suchen = new Button("Suchen", event -> suchen());
        suchen.addThemeVariants(ButtonVariant.PRIMARY);
        // Enter im Suchfeld löst die Suche ebenfalls aus.
        suchen.addClickShortcut(Key.ENTER);

        HorizontalLayout leiste = new HorizontalLayout(suchfeld, suchen);
        leiste.setAlignItems(FlexComponent.Alignment.BASELINE);

        // ---------- Trefferliste ----------
        trefferliste.addColumn(Gast::getGastNr).setHeader("Gastnr.").setAutoWidth(true).setFlexGrow(0);
        trefferliste.addColumn(Gast::getVollerName).setHeader("Name").setAutoWidth(true);
        trefferliste.addColumn(gast -> Anzeigeformat.datum(gast.getGeburtsdatum())).setHeader("Geburtsdatum").setAutoWidth(true);
        trefferliste.addColumn(Gast::getEmail).setHeader("E-Mail").setAutoWidth(true);
        trefferliste.addColumn(gast -> ortAlsText(gast)).setHeader("Ort").setFlexGrow(1);
        trefferliste.setEmptyStateText("Kein Gast gefunden.");
        trefferliste.addThemeVariants(GridVariant.ROW_STRIPES);
        trefferliste.setAllRowsVisible(true);

        // Schritt 3: Der Mitarbeiter wählt den Gast aus → die Seite entscheidet, was dann passiert.
        trefferliste.addItemClickListener(event -> beiAuswahl.accept(event.getItem()));

        // Erst nach der ersten Suche anzeigen.
        trefferliste.setVisible(false);

        setPadding(false);
        add(leiste, trefferliste);
    }

    // Legt fest, was bei jeder neuen Suche passieren soll, z. B. den zuletzt gezeigten Gast ausblenden.
    // Bekommt: die Aktion (Runnable = Methode ohne Parameter). Gibt nichts zurück.
    public void beiNeuerSuche(Runnable aktion) {
        this.beiNeuerSuche = aktion;
    }

    // Setzt die Suche auf den Anfang zurück: Suchfeld leer, Trefferliste ausgeblendet.
    // Der Cursor steht danach im Suchfeld.
    // Bekommt nichts. Gibt nichts zurück.
    public void zuruecksetzen() {
        suchfeld.clear();
        trefferliste.setItems(List.of());
        trefferliste.setVisible(false);
        suchfeld.focus();
    }

    // Klick auf "Suchen" oder Enter (Schritt 3).
    // Bekommt nichts. Gibt nichts zurück.
    private void suchen() {
        try {
            List<Gast> treffer = gastService.sucheGaeste(suchfeld.getValue());
            // Der Seite Bescheid geben, dass neu gesucht wurde (z. B. alten Gast ausblenden).
            beiNeuerSuche.run();
            trefferliste.setItems(treffer);
            trefferliste.setVisible(true);
        } catch (IllegalArgumentException fehler) {
            // Leeres Suchfeld → rote Meldung, die Liste bleibt, wie sie ist.
            Notification meldung = Notification.show(fehler.getMessage(), 6000, Notification.Position.MIDDLE);
            meldung.addThemeVariants(NotificationVariant.ERROR);
        }
    }

    // Ort aus der Adresse für die Tabelle (oder "–", wenn keine Adresse hinterlegt ist).
    private String ortAlsText(Gast gast) {
        if (gast.getAdresse() == null) {
            return "–";
        }
        return gast.getAdresse().getOrt();
    }
}
