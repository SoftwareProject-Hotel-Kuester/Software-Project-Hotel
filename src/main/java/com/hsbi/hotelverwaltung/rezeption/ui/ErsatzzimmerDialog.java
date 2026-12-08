package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Paragraph;

import java.util.List;
import java.util.function.Consumer;

// Popup zur Wahl eines Ersatzzimmers. Gehört zu UC22 E1, Schritt 5 bis 7.
// Zeigt gereinigte, freie Zimmer derselben Klasse und Belegungsart.
//   - "In Zimmer … einchecken" → Check-in ins gewählte Ersatzzimmer
//   - "Abbrechen"              → nichts ändert sich (E1, Schritt 7)
class ErsatzzimmerDialog extends Dialog {

    private final Grid<Zimmer> tabelle = new Grid<>();

    // Bekommt: die Buchung, die möglichen Ersatzzimmer und was bei der Wahl passieren soll.
    ErsatzzimmerDialog(Buchung buchung, List<Zimmer> ersatzzimmer, Consumer<Zimmer> beiWahl) {
        setHeaderTitle("Ersatzzimmer für " + buchung.getGast().getVollerName());
        setWidth("min(32rem, 95vw)");

        Button abbrechen = new Button("Abbrechen", event -> close());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);

        if (ersatzzimmer.isEmpty()) {
            add(new Paragraph("Es ist kein gereinigtes Zimmer derselben Kategorie frei. "
                    + "Bitte Zimmer " + buchung.getZimmer().getZimmerNr() + " reinigen lassen und den Check-in danach wiederholen."));
            getFooter().add(abbrechen);
            return;
        }

        add(new Paragraph("Freie, gereinigte Zimmer derselben Kategorie (" + buchung.getZimmer().getZimmerklasse().getBezeichnung()
                + ", " + buchung.getZimmer().getBelegungsart().getBezeichnung() + "). Der Preis bleibt gleich."));

        tabelle.addColumn(Zimmer::getZimmerNr).setHeader("Zimmer").setAutoWidth(true).setFlexGrow(0);
        tabelle.addColumn(Zimmer::getEtage).setHeader("Etage").setAutoWidth(true).setFlexGrow(0);
        tabelle.addColumn(Zimmer::getKurzbeschreibung).setHeader("Beschreibung").setFlexGrow(1);
        tabelle.setItems(ersatzzimmer);
        tabelle.addThemeVariants(GridVariant.ROW_STRIPES);
        tabelle.setAllRowsVisible(true);
        tabelle.select(ersatzzimmer.get(0));
        add(tabelle);

        Button einchecken = new Button("In gewähltes Zimmer einchecken", event -> {
            Zimmer gewaehlt = tabelle.asSingleSelect().getValue();
            if (gewaehlt == null) {
                return;
            }
            close();
            beiWahl.accept(gewaehlt);
        });
        einchecken.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, einchecken);
    }
}
