// Fynn
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

// Suchleiste mit Trefferliste für Buchungen. Gehört zu UC09 und UC10, jeweils Schritt 2 und 3:
// "Der Mitarbeiter sucht die Buchung über Buchungsnummer oder Gastname und wählt sie aus."
// Beide Seiten nutzen dieselbe Auswahl, nur die Suche und die Aktion danach sind verschieden.
class BuchungAuswahl extends VerticalLayout {

    private final Function<String, List<Buchung>> suche;
    private final TextField suchfeld = new TextField("Buchung suchen");
    private final Grid<Buchung> treffer = new Grid<>();

    // Bekommt:
    // - suche: die Suchmethode des Use Cases, z. B. storniereBuchung::sucheBuchung
    // - beiAuswahl: was passiert, wenn der Mitarbeiter eine Buchung anklickt
    BuchungAuswahl(Function<String, List<Buchung>> suche, Consumer<Buchung> beiAuswahl) {
        this.suche = suche;
        setPadding(false);

        suchfeld.setPlaceholder("Buchungsnummer oder Gastname");
        suchfeld.setWidth("24rem");
        Button suchen = new Button("Suchen", klick -> suchen());
        suchen.addThemeVariants(ButtonVariant.PRIMARY);
        suchen.addClickShortcut(Key.ENTER);
        HorizontalLayout leiste = new HorizontalLayout(suchfeld, suchen);
        leiste.setAlignItems(FlexComponent.Alignment.BASELINE);

        treffer.addColumn(Buchung::getBuchungsNr).setHeader("Nr.").setAutoWidth(true).setFlexGrow(0);
        treffer.addColumn(buchung -> buchung.getGast().getVollerName()).setHeader("Gast").setAutoWidth(true);
        treffer.addColumn(buchung -> buchung.getZimmer().getZimmerNr()).setHeader("Zimmer").setAutoWidth(true);
        treffer.addColumn(buchung -> Anzeige.datum(buchung.getAnreise())).setHeader("Anreise").setAutoWidth(true);
        treffer.addColumn(buchung -> Anzeige.datum(buchung.getAbreise())).setHeader("Abreise").setAutoWidth(true);
        treffer.addColumn(buchung -> Anzeige.preis(buchung.getGesamtpreis())).setHeader("Gesamtpreis").setAutoWidth(true);
        treffer.addColumn(buchung -> buchung.getStatus().getBezeichnung()).setHeader("Status").setFlexGrow(1);
        treffer.setEmptyStateText("Keine passende Buchung gefunden.");
        treffer.addThemeVariants(GridVariant.ROW_STRIPES);
        treffer.setAllRowsVisible(true);
        treffer.addItemClickListener(klick -> beiAuswahl.accept(klick.getItem()));
        treffer.setVisible(false);

        add(leiste, treffer);
    }

    // Klick auf "Suchen" oder Enter.
    private void suchen() {
        try {
            treffer.setItems(suche.apply(suchfeld.getValue()));
            treffer.setVisible(true);
        } catch (IllegalArgumentException fehler) {
            // z. B. leeres Suchfeld
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // Sucht mit demselben Begriff noch einmal, z. B. nach einer Änderung oder Stornierung.
    // So zeigt die Liste gleich den neuen Stand.
    void aktualisieren() {
        if (treffer.isVisible()) {
            suchen();
        }
    }
}