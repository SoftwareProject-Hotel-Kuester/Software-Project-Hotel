package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.AufenthaltService;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.List;

// Seite "Aufenthaltshistorie". Gehört zu UC13 ZeigeAufenthaltshistorie.
// Ablauf: Gast suchen (oder aus "Letzte Aufenthalte" wählen) → "Aufenthalte" → Profil und Aufenthalte
// ansehen → "Details" → AufenthaltDialog. Die Seite ändert keine Daten (Nachbedingung im Bericht).
//
// Aufbau (Design "Schlosspark", gleiche Bausteine wie Check-in und "Gästeprofil bearbeiten"):
//   Kopf: kleine goldene Überschrift "GÄSTE", Titel, kurze Anleitung
//   Listenansicht:
//     Kennzahlen: Im Haus, Anreisen diesen Monat, Aufenthalte gesamt
//     Gastsuche mit Trefferkarten              (Schritte 1 bis 3, Baustein GastSuche)
//     Letzte Aufenthalte (nur bei leerer Suche), damit die Seite nie leer ist
//   Ergebnisbereich (Schritt 4), statt der Listenansicht, sobald ein Gast gewählt ist:
//     "← Zurück zur Liste", Name, Profil als Karte, Aufenthalte als Karten oder Hinweis (E1)
//
// @Route: Die Seite ist unter /gaeste/historie erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen die Historie sehen.
@Route(value = "gaeste/historie", layout = MitarbeiterLayout.class)
@PageTitle("Aufenthaltshistorie | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class AufenthaltshistorieView extends VerticalLayout {

    // Wie viele Aufenthalte die Liste "Letzte Aufenthalte" zeigt.
    private static final int ANZAHL_LETZTE = 8;

    // Für die Gastsuche und zum Laden des Gastes.
    private final GastService gastService;

    // Für die Aufenthalte des Gastes.
    private final AufenthaltService aufenthaltService;

    // ---------- Listenansicht: Kennzahlen, Suche, Letzte Aufenthalte ----------
    private final VerticalLayout listenansicht = new VerticalLayout();
    private final VerticalLayout kennzahlen = new VerticalLayout();
    private final GastSuche gastSuche;
    private final VerticalLayout letzteAufenthalte = new VerticalLayout();

    // ---------- Ergebnisbereich: Profil und Aufenthalte des gewählten Gastes ----------
    private final VerticalLayout ergebnisbereich = new VerticalLayout();
    private final H3 ueberschrift = new H3();
    private final Span unterzeile = new Span();
    private final Div profil = new Div();
    private final VerticalLayout aufenthaltsliste = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt beide Services automatisch.
    // Bekommt: den GastService und den AufenthaltService. Gibt nichts zurück.
    public AufenthaltshistorieView(GastService gastService, AufenthaltService aufenthaltService) {
        this.gastService = gastService;
        this.aufenthaltService = aufenthaltService;

        // Die Suche meldet den gewählten Gast an gastAuswaehlen().
        gastSuche = new GastSuche(gastService, "Aufenthalte", gast -> gastAuswaehlen(gast));
        // Bei leerer Suche "Letzte Aufenthalte" zeigen, sonst nur die Treffer.
        gastSuche.beiNeuerSuche(() -> letzteAufenthalte.setVisible(gastSuche.istLeer()));

        kennzahlen.setPadding(false);
        letzteAufenthalte.setPadding(false);
        listenansicht.setPadding(false);
        listenansicht.add(kennzahlen, gastSuche, letzteAufenthalte);

        add(Anzeigebausteine.seitenkopf("Gäste", new H2("Aufenthaltshistorie"),
                        "Gast suchen oder aus „Letzte Aufenthalte“ wählen, um alle seine Aufenthalte zu sehen."),
                listenansicht, erstelleErgebnisbereich());
        uebersichtLaden();
    }

    // ---------- Aufbau der Seite ----------

    // Bereich mit "Zurück", Name, Profil-Karte und Aufenthalten. Anfangs versteckt.
    private VerticalLayout erstelleErgebnisbereich() {
        Button zurueck = new Button("Zurück zur Liste", VaadinIcon.ARROW_LEFT.create(), event -> zurueckZurListe());
        zurueck.addThemeVariants(ButtonVariant.TERTIARY);

        // Name als Überschrift, Gastnummer und Konto grau darunter (wie bei "Gästeprofil bearbeiten").
        ueberschrift.getStyle().set("margin", "0");
        unterzeile.addClassName("nebentext");
        VerticalLayout kopfDesGastes = new VerticalLayout(ueberschrift, unterzeile);
        kopfDesGastes.setPadding(false);
        kopfDesGastes.setSpacing(false);

        // Profil: zwei Spalten "Bezeichnung – Wert" (Klasse "datenliste") in einer hellen Karte.
        profil.addClassName("datenliste");
        Card profilKarte = new Card();
        profilKarte.addClassName("aura-surface-solid");
        profilKarte.setWidthFull();
        profilKarte.add(Anzeigebausteine.abschnittstitel("Profil"), profil);

        aufenthaltsliste.setPadding(false);

        ergebnisbereich.add(zurueck, kopfDesGastes, profilKarte, aufenthaltsliste);
        ergebnisbereich.setPadding(false);
        ergebnisbereich.setVisible(false);
        return ergebnisbereich;
    }

    // Lädt Kennzahlen und die Liste "Letzte Aufenthalte" neu.
    private void uebersichtLaden() {
        LocalDate heute = LocalDate.now();
        kennzahlen.removeAll();
        kennzahlen.add(Anzeigebausteine.kennzahlenzeile(
                Anzeigebausteine.kennzahl("Im Haus", aufenthaltService.anzahlImHaus()),
                Anzeigebausteine.kennzahl("Anreisen diesen Monat", aufenthaltService.anzahlAnreisenDiesenMonat(heute)),
                Anzeigebausteine.kennzahl("Aufenthalte gesamt", aufenthaltService.anzahlAufenthalteGesamt())));

        letzteAufenthalte.removeAll();
        letzteAufenthalte.add(Anzeigebausteine.abschnittstitel("Letzte Aufenthalte"));
        List<Buchung> buchungen = aufenthaltService.letzteAufenthalte(heute, ANZAHL_LETZTE);
        if (buchungen.isEmpty()) {
            letzteAufenthalte.add(nebentext("Noch keine Aufenthalte."));
        }
        for (Buchung buchung : buchungen) {
            Gast gast = buchung.getGast();
            String details = "Gastnr. " + gast.getGastNr() + " · Buchung " + buchung.getBuchungsNr()
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte());
            Button oeffnen = new Button("Aufenthalte", VaadinIcon.ARROW_RIGHT.create(), event -> gastAuswaehlen(gast));
            oeffnen.setIconAfterText(true);
            letzteAufenthalte.add(Anzeigebausteine.karte(gast.getVollerName(), details,
                    Anzeigebausteine.datumsBlock("Anreise", buchung.getAnreise(), heute),
                    zimmer(buchung), statusKennzeichen(buchung), oeffnen));
        }
        letzteAufenthalte.setVisible(gastSuche.istLeer());
    }

    // ---------- Ablauf ----------

    // Der Mitarbeiter hat bei einem Gast "Aufenthalte" geklickt (UC13 Schritt 4).
    // Lädt den aktuellen Stand des Gastes und seine Aufenthalte und zeigt beides an.
    // Bekommt: den gewählten Gast. Gibt nichts zurück.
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

        ueberschrift.setText(gast.getVollerName());
        unterzeile.setText("Gastnummer " + gast.getGastNr() + " · "
                + (gast.isHatKonto() ? "mit Konto im Gästeportal" : "ohne Konto im Gästeportal"));
        profilAnzeigen(gast);
        aufenthalteAnzeigen(aufenthalte);

        listenansicht.setVisible(false);
        ergebnisbereich.setVisible(true);
    }

    // "Zurück zur Liste": Ergebnis ausblenden, Liste wieder zeigen.
    private void zurueckZurListe() {
        ergebnisbereich.setVisible(false);
        listenansicht.setVisible(true);
    }

    // Schritt 4 oder E1: Aufenthalte als Karten (neueste zuerst) oder der Hinweis, dass es keine gibt.
    // Jede Karte hat "Details" → AufenthaltDialog (Schritte 5 und 6).
    private void aufenthalteAnzeigen(List<Buchung> aufenthalte) {
        LocalDate heute = LocalDate.now();
        aufenthaltsliste.removeAll();
        aufenthaltsliste.add(Anzeigebausteine.abschnittstitel("Aufenthalte (" + aufenthalte.size() + ")"));
        if (aufenthalte.isEmpty()) {
            aufenthaltsliste.add(nebentext("Für diesen Gast liegt bisher kein Aufenthalt vor."));
            return;
        }
        for (Buchung buchung : aufenthalte) {
            String titel = "Buchung " + buchung.getBuchungsNr();
            String details = "bis " + buchung.getAbreise().format(Anzeigebausteine.KURZES_DATUM)
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte())
                    + " · " + Anzeigeformat.preis(buchung.getGesamtpreis());
            Button oeffnen = new Button("Details", VaadinIcon.ARROW_RIGHT.create(),
                    event -> new AufenthaltDialog(buchung).open());
            oeffnen.setIconAfterText(true);
            aufenthaltsliste.add(Anzeigebausteine.karte(titel, details,
                    Anzeigebausteine.datumsBlock("Anreise", buchung.getAnreise(), heute),
                    zimmer(buchung), statusKennzeichen(buchung), oeffnen));
        }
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
    }

    // Fügt dem Profilkasten eine Zeile hinzu: Bezeichnung (grau) links, Wert rechts.
    private void profilZeile(String bezeichnung, String wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        profil.add(titel, new Span(wert));
    }

    // Zimmerspalte der Karten: "Zimmer 102" und darunter grau die Kategorie.
    private VerticalLayout zimmer(Buchung buchung) {
        return Anzeigebausteine.zweizeilig("Zimmer " + buchung.getZimmer().getZimmerNr(),
                buchung.getZimmer().getZimmerklasse().getBezeichnung() + ", "
                        + buchung.getZimmer().getBelegungsart().getBezeichnung(), "13em");
    }

    // Einheitliche Statusanzeige wie beim Check-in und Check-out:
    // im Haus = grün, abgereist = neutral, gebucht (kommt noch) = blau, storniert = rot.
    private Badge statusKennzeichen(Buchung buchung) {
        if (aufenthaltService.istAktuell(buchung)) {
            return Anzeigebausteine.status("Im Haus", Anzeigebausteine.GRUEN);
        }
        if (buchung.getStatus() == Buchungsstatus.AUSGECHECKT) {
            return Anzeigebausteine.status("Abgereist", Anzeigebausteine.NEUTRAL);
        }
        if (buchung.getStatus() == Buchungsstatus.STORNIERT) {
            return Anzeigebausteine.status("Storniert", Anzeigebausteine.ROT);
        }
        return Anzeigebausteine.status("Gebucht", Anzeigebausteine.BLAU);
    }

    // Grauer Hinweistext.
    private Paragraph nebentext(String text) {
        Paragraph absatz = new Paragraph(text);
        absatz.addClassName("nebentext");
        return absatz;
    }

    // Leere oder fehlende Angaben als "–" anzeigen.
    private String textOderStrich(String text) {
        if (text == null || text.isBlank()) {
            return "–";
        }
        return text;
    }
}
