package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.AufenthaltService;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.List;

// Seite "Aufenthaltshistorie". Gehört zu UC13 ZeigeAufenthaltshistorie.
// Ablauf: Gast suchen → anklicken → Profil und Aufenthalte ansehen → Aufenthalt anklicken → Details.
// Die Seite ändert keine Daten, sie zeigt nur an (Nachbedingung im Bericht).
//
// Aufbau der Seite von oben nach unten:
//   1. Gastsuche mit Trefferliste   (Schritte 1 bis 3, Baustein GastSuche aus UC12)
//   2. Profil des Gastes            (Schritt 4)
//   3. Liste der Aufenthalte        (Schritt 4, neueste zuerst) oder Hinweis (E1)
//   Klick auf einen Aufenthalt → AufenthaltDialog (Schritte 5 und 6)
//
// @Route: Die Seite ist unter /gaeste/historie erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen die Historie sehen.
@Route(value = "gaeste/historie", layout = MitarbeiterLayout.class)
@PageTitle("Aufenthaltshistorie | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class AufenthaltshistorieView extends VerticalLayout {

    // Für die Gastsuche und zum Laden des Gastes.
    private final GastService gastService;

    // Für die Aufenthalte des Gastes.
    private final AufenthaltService aufenthaltService;

    // ---------- 2. und 3.: Bereich mit Profil und Aufenthalten ----------
    private final VerticalLayout ergebnisbereich = new VerticalLayout();
    private final H3 ueberschrift = new H3();
    private final Div profil = new Div();
    private final Grid<Buchung> aufenthaltsliste = new Grid<>();
    private final Paragraph keinAufenthalt = new Paragraph("Für diesen Gast liegt bisher kein Aufenthalt vor.");

    // Konstruktor: baut die Seite auf. Spring übergibt beide Services automatisch.
    // Bekommt: den GastService und den AufenthaltService. Gibt nichts zurück.
    public AufenthaltshistorieView(GastService gastService, AufenthaltService aufenthaltService) {
        this.gastService = gastService;
        this.aufenthaltService = aufenthaltService;

        // Die Suche meldet den angeklickten Gast an gastAuswaehlen().
        GastSuche gastSuche = new GastSuche(gastService, gast -> gastAuswaehlen(gast));
        // Bei einer neuen Suche den zuletzt gezeigten Gast ausblenden.
        gastSuche.beiNeuerSuche(() -> ergebnisbereich.setVisible(false));

        add(new H2("Aufenthaltshistorie"), gastSuche, erstelleErgebnisbereich());
    }

    // ---------- Aufbau der Seite ----------

    // Bereich mit Überschrift, Profil, Aufenthaltsliste und Hinweis für E1.
    // Bekommt nichts. Gibt zurück: den Bereich (anfangs versteckt).
    private VerticalLayout erstelleErgebnisbereich() {
        // Profil als grauer Kasten mit zwei Spalten: links die Bezeichnung, rechts der Wert.
        // "grid" ordnet die Zeilen wie eine Tabelle an, damit alle Werte bündig untereinander stehen.
        profil.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "max-content 1fr")
                .set("column-gap", "1.5rem")
                .set("row-gap", "0.35rem")
                .set("background-color", "#eef1f5")
                .set("border-radius", "8px")
                .set("padding", "0.75rem 1rem");

        // Spalten der Aufenthaltsliste (Schritt 4).
        aufenthaltsliste.addColumn(Buchung::getBuchungsNr).setHeader("Buchungsnr.").setAutoWidth(true).setFlexGrow(0);
        aufenthaltsliste.addColumn(buchung -> Anzeigeformat.datum(buchung.getAnreise())).setHeader("Anreise").setAutoWidth(true);
        aufenthaltsliste.addColumn(buchung -> Anzeigeformat.datum(buchung.getAbreise())).setHeader("Abreise").setAutoWidth(true);
        aufenthaltsliste.addColumn(Buchung::anzahlNaechte).setHeader("Nächte").setAutoWidth(true).setFlexGrow(0);
        aufenthaltsliste.addColumn(buchung -> buchung.getZimmer().getKurzbeschreibung()).setHeader("Zimmer").setFlexGrow(1);
        aufenthaltsliste.addColumn(buchung -> Anzeigeformat.preis(buchung.getGesamtpreis())).setHeader("Gesamtpreis").setAutoWidth(true);
        // Status als farbiges Kennzeichen: aktuelle Aufenthalte grün, alle anderen grau.
        aufenthaltsliste.addComponentColumn(buchung -> statusKennzeichen(buchung)).setHeader("Status").setAutoWidth(true);
        aufenthaltsliste.addThemeVariants(GridVariant.ROW_STRIPES);
        aufenthaltsliste.setAllRowsVisible(true);

        // Schritt 5: Klick auf einen Aufenthalt → Details anzeigen (Schritt 6).
        aufenthaltsliste.addItemClickListener(event -> new AufenthaltDialog(event.getItem()).open());

        ergebnisbereich.add(ueberschrift, profil, new H3("Aufenthalte"), aufenthaltsliste, keinAufenthalt);
        ergebnisbereich.setPadding(false);
        ergebnisbereich.setVisible(false);
        return ergebnisbereich;
    }

    // ---------- Ablauf ----------

    // Der Mitarbeiter hat einen Gast in der Trefferliste angeklickt (UC13 Schritt 4).
    // Lädt den aktuellen Stand des Gastes und seine Aufenthalte und zeigt beides an.
    // Bekommt: den angeklickten Gast. Gibt nichts zurück.
    private void gastAuswaehlen(Gast angeklickt) {
        Gast gast;
        List<Buchung> aufenthalte;
        try {
            gast = gastService.ladeGast(angeklickt.getGastNr());
            aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());
        } catch (IllegalArgumentException fehler) {
            // Kann passieren, wenn der Gast inzwischen gelöscht wurde.
            Notification meldung = Notification.show(fehler.getMessage(), 6000, Notification.Position.MIDDLE);
            meldung.addThemeVariants(NotificationVariant.ERROR);
            return;
        }

        ueberschrift.setText(gast.getVollerName() + " · Gastnummer " + gast.getGastNr());
        profilAnzeigen(gast);

        // Schritt 4 oder E1: Liste zeigen, wenn es Aufenthalte gibt, sonst den Hinweis.
        boolean hatAufenthalte = !aufenthalte.isEmpty();
        aufenthaltsliste.setItems(aufenthalte);
        aufenthaltsliste.setVisible(hatAufenthalte);
        keinAufenthalt.setVisible(!hatAufenthalte);

        ergebnisbereich.setVisible(true);
    }

    // Füllt den Profilkasten mit den Daten des Gastes (nur lesen, keine Eingabefelder).
    // Bekommt: den Gast. Gibt nichts zurück.
    private void profilAnzeigen(Gast gast) {
        profil.removeAll();
        profilZeile("Geburtsdatum", Anzeigeformat.datum(gast.getGeburtsdatum()));
        profilZeile("E-Mail", gast.getEmail());
        profilZeile("Telefon", textOderStrich(gast.getTelefon()));
        if (gast.getAdresse() != null) {
            profilZeile("Anschrift", gast.getAdresse().alsText() + ", " + gast.getAdresse().getLand());
        }
        profilZeile("Präferenzen", textOderStrich(gast.getPraeferenzen()));
        profilZeile("Konto im Gästeportal", gast.isHatKonto() ? "ja" : "nein");
    }

    // Fügt dem Profilkasten eine Zeile hinzu: Bezeichnung (grau) links, Wert rechts.
    // Bekommt: Bezeichnung und Wert. Gibt nichts zurück.
    private void profilZeile(String bezeichnung, String wert) {
        Span titel = new Span(bezeichnung);
        titel.getStyle().set("color", "#5f6b7a");
        profil.add(titel, new Span(wert));
    }

    // Farbiges Kennzeichen für die Spalte "Status".
    // Aktuelle Aufenthalte (siehe AufenthaltService.istAktuell) sind grün und tragen "aktuell" davor.
    // Bekommt: die Buchung. Gibt zurück: das Kennzeichen.
    private Span statusKennzeichen(Buchung buchung) {
        String status = buchung.getStatus().getBezeichnung();
        Span kennzeichen;
        if (aufenthaltService.istAktuell(buchung, LocalDate.now())) {
            kennzeichen = new Span("aktuell · " + status);
            kennzeichen.getStyle().set("color", "#1b7a3a").set("background-color", "#e3f6e9").set("font-weight", "600");
        } else {
            kennzeichen = new Span(status);
            kennzeichen.getStyle().set("color", "#3d4a5c").set("background-color", "#eef1f5");
        }
        kennzeichen.getStyle().set("border-radius", "999px").set("padding", "0.1em 0.6em");
        return kennzeichen;
    }

    // Leere oder fehlende Angaben als "–" anzeigen.
    private String textOderStrich(String text) {
        if (text == null || text.isBlank()) {
            return "–";
        }
        return text;
    }
}
