package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
// Seite "Zimmerverwaltung" der Hotelleitung. Gehört zu UC01 LegeZimmerAn, UC02 ÄndereZimmer und UC34 LöscheZimmer.
// Oben die Buttons, darunter alle Zimmer. Eine Zeile anklicken wählt das Zimmer aus (UC02, Schritt 3).
// @Route: erreichbar unter /verwaltung/zimmer. @PageTitle: Text im Browser-Tab.
// @RolesAllowed("HOTELLEITUNG"): Nur die Hotelleitung darf die Seite öffnen, alle anderen werden abgewiesen.
@Route(value = "verwaltung/zimmer", layout = MitarbeiterLayout.class)
// extends VerticalLayout: Die Bestandteile der Seite stehen untereinander.
@PageTitle("Zimmerverwaltung | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class ZimmerverwaltungView extends VerticalLayout {

    private final ZimmerService zimmerService;

    // Grid = Tabelle, jede Zeile ist ein Zimmer.
    private final Grid<Zimmer> tabelle = new Grid<>();

    // Nur klickbar, wenn ein Zimmer ausgewählt ist.
    private final Button bearbeiten = new Button("Bearbeiten");
    private final Button loeschen = new Button("Löschen");

    // null heißt: Es ist keins ausgewählt.
    private Zimmer ausgewaehltesZimmer;

    // Baut die Seite auf. Spring übergibt den ZimmerService automatisch.
    public ZimmerverwaltungView(ZimmerService zimmerService) {
        this.zimmerService = zimmerService;

        // Schritt 1: "Zimmer anlegen" öffnet das Fenster (UC01, Schritt 1). Danach wird die Tabelle neu geladen.
        Button zimmerAnlegen = new Button("Zimmer anlegen",
                klick -> new ZimmerAnlegenDialog(zimmerService, this::tabelleAktualisieren).open());
        zimmerAnlegen.addThemeVariants(ButtonVariant.PRIMARY);

        // Schritt 2: "Bearbeiten" öffnet die Maske mit den Daten des Zimmers (UC02, Schritte 1 und 4).
        bearbeiten.addClickListener(klick ->
                new ZimmerBearbeitenDialog(zimmerService, ausgewaehltesZimmer, this::tabelleAktualisieren).open());

        // Schritt 3: "Löschen" ist rot und fragt erst nach (UC34).
        loeschen.addThemeVariants(ButtonVariant.ERROR);
        loeschen.addClickListener(klick -> zeigeLoeschRueckfrage());

        // Am Anfang ist nichts ausgewählt, also beide Buttons aus.
        bearbeiten.setEnabled(false);
        loeschen.setEnabled(false);

        // HorizontalLayout: Die Buttons stehen nebeneinander.
        HorizontalLayout buttonLeiste = new HorizontalLayout(zimmerAnlegen, bearbeiten, loeschen);

        erstelleTabelle();
        tabelleAktualisieren();

        add(new H2("Übersicht aller Zimmer"), buttonLeiste, tabelle);
    }

    // Legt die Spalten fest und reagiert auf die Auswahl einer Zeile.
    private void erstelleTabelle() {
        // addComponentColumn zeigt in jeder Zelle ein Bauteil statt Text, hier den Auswahlkreis.
        tabelle.addComponentColumn(zimmer -> erstelleAuswahlKreis(zimmer))
                .setAutoWidth(true)
                .setFlexGrow(0);

        tabelle.addColumn(zimmer -> zimmer.getZimmerNr()).setHeader("Zimmer-Nr.");
        tabelle.addColumn(zimmer -> zimmer.getEtage()).setHeader("Etage");
        tabelle.addColumn(zimmer -> zimmer.getZimmerklasse().getBezeichnung()).setHeader("Klasse");
        tabelle.addColumn(zimmer -> zimmer.getBelegungsart().getBezeichnung()).setHeader("Belegungsart");
        // Belegung und Reinigung stehen auf der Seite "Zimmerstatus" (Gruppe 7), sonst stünde alles doppelt.

        // Alle Zeilen ohne eigenen Scrollbalken.
        tabelle.setAllRowsVisible(true);

        // asSingleSelect: Es ist immer nur ein Zimmer ausgewählt (UC02, Schritt 3).
        tabelle.asSingleSelect().addValueChangeListener(auswahl -> zimmerAuswaehlen(auswahl.getValue()));
    }

    // Gibt den Kreis vorne in der Zeile zurück: mit Punkt, wenn das Zimmer ausgewählt ist, sonst leer.
    private Icon erstelleAuswahlKreis(Zimmer zimmer) {
        // VaadinIcon: fertige, kostenlose Symbole von Vaadin.
        if (zimmer == ausgewaehltesZimmer) {
            return VaadinIcon.DOT_CIRCLE.create();
        } else {
            return VaadinIcon.CIRCLE_THIN.create();
        }
    }

    // Merkt sich das gewählte Zimmer (oder null) und schaltet die Buttons passend an oder aus.
    private void zimmerAuswaehlen(Zimmer zimmer) {
        ausgewaehltesZimmer = zimmer;

        boolean istEinZimmerAusgewaehlt = zimmer != null;
        bearbeiten.setEnabled(istEinZimmerAusgewaehlt);
        loeschen.setEnabled(istEinZimmerAusgewaehlt);

        // Tabelle neu zeichnen, damit die Auswahlkreise stimmen.
        tabelle.getDataProvider().refreshAll();
    }

    // Fragt nach, ob das Zimmer wirklich gelöscht werden soll (UC34, Schritt 4), damit ein Fehlklick nichts löscht.
    // "Abbrechen" schließt nur die Rückfrage (UC34, E2).
    private void zeigeLoeschRueckfrage() {
        Dialog rueckfrage = new Dialog();
        rueckfrage.setHeaderTitle("Zimmer löschen");
        rueckfrage.add(new Paragraph("Soll Zimmer " + ausgewaehltesZimmer.getZimmerNr() + " wirklich gelöscht werden?"));

        Button abbrechen = new Button("Abbrechen", klick -> rueckfrage.close());
        Button jaLoeschen = new Button("Löschen", klick -> {
            rueckfrage.close();
            zimmerLoeschen();
        });
        jaLoeschen.addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.ERROR);
        rueckfrage.getFooter().add(abbrechen, jaLoeschen);

        rueckfrage.open();
    }

    // Löscht das gewählte Zimmer und lädt die Tabelle neu (UC34, Schritte 5 bis 7).
    // Lehnt der Service ab (z. B. wegen Buchungen), erscheint seine Meldung (UC34, E1).
    private void zimmerLoeschen() {
        int zimmerNr = ausgewaehltesZimmer.getZimmerNr();
        try {
            zimmerService.zimmerLoeschen(zimmerNr);
            Notification erfolg = Notification.show("Zimmer " + zimmerNr + " wurde gelöscht.");
            erfolg.addThemeVariants(NotificationVariant.SUCCESS);
            tabelleAktualisieren();
        } catch (IllegalArgumentException fehler) {
            Notification meldung = Notification.show(fehler.getMessage());
            meldung.addThemeVariants(NotificationVariant.ERROR);
        }
    }

    // Lädt alle Zimmer neu (beim Öffnen und nach jeder Änderung). Danach ist nichts ausgewählt.
    private void tabelleAktualisieren() {
        tabelle.setItems(zimmerService.alleZimmer());
        tabelle.deselectAll();
        zimmerAuswaehlen(null);
    }
}
