package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.List;

// Seite "Zimmerverwaltung" der Hotelleitung (wie im Mockup "Übersicht aller Zimmer").
// Gehört zu UC01 LegeZimmerAn, UC02 ÄndereZimmer und UC34 LöscheZimmer.
// Oben stehen Titel, Anzahl der Zimmer und der Button "Zimmer anlegen", darunter eine Tabelle mit allen Zimmern.
// Jede Zeile hat rechts zwei Symbole: Bearbeiten (Stift) und Löschen (Mülleimer).
// So wählt man das Zimmer und die Aktion mit einem Klick (UC02, Schritt 3).
//
// @Route: Die Seite ist im Browser unter http://localhost:8080/verwaltung/zimmer erreichbar.
// @PageTitle: Text im Browser-Tab.
// @RolesAllowed("HOTELLEITUNG"): Nur angemeldete Personen mit der Rolle Hotelleitung dürfen die Seite öffnen.
//   Laut UC01, UC02 und UC34 ist die Hotelleitung der einzige Nutzer. Wer nicht angemeldet ist,
//   landet automatisch auf der Login-Seite. Ein normaler Mitarbeiter oder Gast wird abgewiesen.
@Route(value = "verwaltung/zimmer", layout = MitarbeiterLayout.class)
// extends VerticalLayout: Die Bestandteile der Seite stehen untereinander.
@PageTitle("Zimmerverwaltung | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class ZimmerverwaltungView extends VerticalLayout {

    // Über den Service werden die Zimmer geladen, geändert und gelöscht (View → Service → Datenbank).
    private final ZimmerService zimmerService;

    // Grid = Tabelle. Jede Zeile ist ein Zimmer.
    private final Grid<Zimmer> tabelle = new Grid<>();

    // Grauer Text unter dem Titel, z. B. "9 Zimmer".
    private final Paragraph anzahl = new Paragraph();

    // Baut die Seite auf. Wird jedes Mal aufgerufen, wenn jemand die Seite öffnet.
    // Bekommt: den ZimmerService (Spring übergibt ihn automatisch). Gibt nichts zurück.
    public ZimmerverwaltungView(ZimmerService zimmerService) {
        this.zimmerService = zimmerService;

        // UC01, Schritt 1: Die Hotelleitung ruft die Funktion "Zimmer anlegen" auf.
        // Der Klick öffnet das Fenster. Nach dem Speichern ruft das Fenster
        // tabelleAktualisieren() auf, damit das neue Zimmer sofort in der Tabelle steht.
        Button zimmerAnlegen = new Button("Zimmer anlegen", VaadinIcon.PLUS.create(),
                klick -> new ZimmerAnlegenDialog(zimmerService, this::tabelleAktualisieren).open());
        zimmerAnlegen.addThemeVariants(ButtonVariant.PRIMARY);

        // Kopfbereich: Titel und Anzahl links, Button rechts, unten bündig.
        anzahl.addClassName("nebentext");
        VerticalLayout titel = new VerticalLayout(new H2("Übersicht aller Zimmer"), anzahl);
        titel.setPadding(false);
        titel.setSpacing(false);
        HorizontalLayout kopf = new HorizontalLayout(titel, zimmerAnlegen);
        kopf.setWidthFull();
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        kopf.setAlignItems(FlexComponent.Alignment.END);

        // Hinweis unter der Tabelle.
        Paragraph hinweis = new Paragraph("Klick auf eine Spaltenüberschrift sortiert. "
                + "Belegung und Reinigung stehen unter „Zimmerstatus“.");
        hinweis.addClassName("nebentext");

        erstelleTabelle();
        tabelleAktualisieren();

        add(kopf, tabelle, hinweis);
    }

    // Legt die Spalten der Tabelle fest (wie im Mockup).
    // Bekommt: nichts. Gibt nichts zurück.
    private void erstelleTabelle() {
        // Jede Spalte bekommt ein Zimmer und gibt den Text für die Zelle zurück.
        // setSortable(true): Ein Klick auf die Überschrift sortiert die Tabelle nach dieser Spalte.
        tabelle.addColumn(zimmer -> zimmer.getZimmerNr()).setHeader("Zimmer-Nr.").setSortable(true);
        tabelle.addColumn(zimmer -> zimmer.getEtage()).setHeader("Etage").setSortable(true);
        // setComparator: Sortiert nach der Reihenfolge im Enum (Economy, Standard, Premium)
        // statt nach dem Alphabet, sonst stünde Premium vor Standard.
        tabelle.addColumn(zimmer -> zimmer.getZimmerklasse().getBezeichnung()).setHeader("Klasse")
                .setComparator(zimmer -> zimmer.getZimmerklasse());
        tabelle.addColumn(zimmer -> zimmer.getBelegungsart().getBezeichnung()).setHeader("Belegungsart")
                .setComparator(zimmer -> zimmer.getBelegungsart());
        // Belegung und Reinigungsstatus stehen hier bewusst nicht.
        // Dafür gibt es die eigene Seite "Zimmerstatus" (Gruppe 7), sonst stünde alles doppelt.

        // Letzte Spalte: die Buttons Bearbeiten und Löschen.
        // addComponentColumn zeigt in jeder Zelle ein Bauteil statt Text.
        // setFlexGrow(0) und setAutoWidth(true): Die Spalte ist nur so breit wie die Buttons.
        tabelle.addComponentColumn(zimmer -> erstelleAktionen(zimmer)).setHeader("Aktionen")
                .setAutoWidth(true).setFlexGrow(0);

        // Alle Zeilen anzeigen, ohne eigenen Scrollbalken in der Tabelle.
        tabelle.setAllRowsVisible(true);
        tabelle.setEmptyStateText("Noch keine Zimmer angelegt.");
    }

    // Erstellt die zwei Buttons für eine Zeile.
    // Bekommt: das Zimmer der Zeile.
    // Gibt zurück: die Buttons nebeneinander.
    private HorizontalLayout erstelleAktionen(Zimmer zimmer) {
        // UC02, Schritt 1 und 4: Der Stift öffnet die Maske mit den Daten dieses Zimmers.
        Button bearbeiten = new Button(VaadinIcon.EDIT.create(),
                klick -> new ZimmerBearbeitenDialog(zimmerService, zimmer, this::tabelleAktualisieren).open());
        bearbeiten.addThemeVariants(ButtonVariant.TERTIARY);
        bearbeiten.setTooltipText("Bearbeiten");

        // UC34: Der Mülleimer fragt erst nach. ERROR färbt ihn rot, damit man sieht, dass er etwas entfernt.
        Button loeschen = new Button(VaadinIcon.TRASH.create(), klick -> zeigeLoeschRueckfrage(zimmer));
        loeschen.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.ERROR);
        loeschen.setTooltipText("Löschen");

        return new HorizontalLayout(bearbeiten, loeschen);
    }

    // Zeigt ein Fenster mit der Frage, ob das Zimmer wirklich gelöscht werden soll (UC34, Schritt 4).
    // Die Rückfrage verhindert, dass ein Zimmer durch einen Fehlklick verschwindet.
    // "Abbrechen" schließt nur die Rückfrage, das Zimmer bleibt unverändert (UC34, E2).
    // Bekommt: das Zimmer, das gelöscht werden soll. Gibt nichts zurück.
    private void zeigeLoeschRueckfrage(Zimmer zimmer) {
        Dialog rueckfrage = new Dialog();
        rueckfrage.setHeaderTitle("Zimmer löschen");
        rueckfrage.add(new Paragraph("Soll Zimmer " + zimmer.getZimmerNr() + " wirklich gelöscht werden?"));

        Button abbrechen = new Button("Abbrechen", klick -> rueckfrage.close());
        Button jaLoeschen = new Button("Löschen", klick -> {
            rueckfrage.close();
            zimmerLoeschen(zimmer.getZimmerNr());
        });
        jaLoeschen.addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.ERROR);
        rueckfrage.getFooter().add(abbrechen, jaLoeschen);

        rueckfrage.open();
    }

    // Löscht das Zimmer über den ZimmerService und lädt die Tabelle neu (UC34, Schritte 5 bis 7).
    // Hat das Zimmer Buchungen, lehnt der Service das Löschen ab und hier erscheint die Meldung (UC34, E1).
    // Bekommt: die Zimmernummer. Gibt nichts zurück.
    private void zimmerLoeschen(int zimmerNr) {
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

    // Lädt alle Zimmer neu aus der Datenbank, zeigt sie in der Tabelle und zählt sie.
    // Wird beim Öffnen der Seite und nach jedem Anlegen, Ändern oder Löschen aufgerufen.
    // Bekommt: nichts. Gibt nichts zurück.
    private void tabelleAktualisieren() {
        List<Zimmer> alleZimmer = zimmerService.alleZimmer();
        tabelle.setItems(alleZimmer);
        anzahl.setText(alleZimmer.size() + " Zimmer");
    }
}
