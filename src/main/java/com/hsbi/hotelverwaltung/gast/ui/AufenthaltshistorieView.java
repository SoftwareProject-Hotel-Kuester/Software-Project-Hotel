// Ben
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.AufenthaltService;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Seite "Aufenthaltshistorie". Gehört zu UC13 ZeigeAufenthaltshistorie.
// Ablauf: Gast suchen (oder aus "Letzte Aufenthalte" wählen) → "Aufenthalte" → Profil und Aufenthalte
// ansehen → "Details" → AufenthaltDialog. Die Seite ändert keine Daten (Nachbedingung im Bericht).
//
// Aufbau: Kopf, Suche und Detailbereich kommen aus GastSeite (gemeinsam mit "Gästeprofil bearbeiten").
// Hier steht nur, was zu UC13 gehört:
//   Kennzahlen: Im Haus, Anreisen diesen Monat, Aufenthalte gesamt
//   Startliste "Letzte Aufenthalte"
//   Detailbereich (Schritt 4): Profil als Karte, Aufenthalte als Karten oder Hinweis (E1)
//
// @Route: Die Seite ist unter /gaeste/historie erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen die Historie sehen.
@Route(value = "gaeste/historie", layout = MitarbeiterLayout.class)
@PageTitle("Aufenthaltshistorie | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class AufenthaltshistorieView extends GastSeite {

    // Wie viele Aufenthalte die Liste "Letzte Aufenthalte" zeigt.
    private static final int ANZAHL_LETZTE = 8;

    private final GastService gastService;
    private final AufenthaltService aufenthaltService;

    // Detailbereich: Profil (nur lesen) und Aufenthalte des gewählten Gastes.
    private final Card profilKarte = Anzeigebausteine.helleKarte();
    private final VerticalLayout aufenthaltsliste = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt beide Services automatisch.
    public AufenthaltshistorieView(GastService gastService, AufenthaltService aufenthaltService) {
        super(gastService, "Aufenthaltshistorie",
                "Gast suchen oder aus „Letzte Aufenthalte“ wählen, um alle seine Aufenthalte zu sehen.", "Aufenthalte");
        this.gastService = gastService;
        this.aufenthaltService = aufenthaltService;

        profilKarte.setWidthFull();
        aufenthaltsliste.setPadding(false);
        detailInhalt(profilKarte, aufenthaltsliste);
        uebersichtLaden();
    }

    // Lädt Kennzahlen und die Liste "Letzte Aufenthalte" neu.
    private void uebersichtLaden() {
        LocalDate heute = LocalDate.now();
        zeigeKennzahlen(
                Anzeigebausteine.kennzahl("Im Haus", aufenthaltService.anzahlImHaus()),
                Anzeigebausteine.kennzahl("Anreisen diesen Monat", aufenthaltService.anzahlAnreisenDiesenMonat(heute)),
                Anzeigebausteine.kennzahl("Aufenthalte gesamt", aufenthaltService.anzahlAufenthalteGesamt()));

        List<Card> karten = new ArrayList<>();
        for (Buchung buchung : aufenthaltService.letzteAufenthalte(heute, ANZAHL_LETZTE)) {
            Gast gast = buchung.getGast();
            String details = "Gastnr. " + gast.getGastNr() + " · Buchung " + buchung.getBuchungsNr()
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte());
            karten.add(aufenthaltKarte(gast.getVollerName(), details, buchung,
                    Anzeigebausteine.pfeilKnopf("Aufenthalte", () -> gastAuswaehlen(gast))));
        }
        zeigeStartliste("Letzte Aufenthalte", "Noch keine Aufenthalte.", karten);
    }

    // Der Mitarbeiter hat bei einem Gast "Aufenthalte" geklickt (UC13 Schritt 4).
    // Lädt den aktuellen Stand des Gastes und seine Aufenthalte und zeigt beides an.
    @Override
    protected void gastAuswaehlen(Gast angeklickt) {
        Gast gast;
        List<Buchung> aufenthalte;
        try {
            gast = gastService.ladeGast(angeklickt.getGastNr());
            aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());
        } catch (IllegalArgumentException fehler) {
            // Kann passieren, wenn der Gast inzwischen gelöscht wurde.
            Anzeigebausteine.meldeFehler(fehler.getMessage());
            return;
        }

        // Profil: zwei Spalten "Bezeichnung – Wert" (Klasse "datenliste"), nur lesen.
        Div profil = Anzeigebausteine.datenliste(
                "Geburtsdatum", Anzeigebausteine.datum(gast.getGeburtsdatum()),
                "E-Mail", gast.getEmail(),
                "Telefon", Anzeigebausteine.textOderStrich(gast.getTelefon()),
                "Anschrift", gast.getAdresse() == null ? "–" : gast.getAdresse().alsText() + ", " + gast.getAdresse().getLand(),
                "Präferenzen", Anzeigebausteine.textOderStrich(gast.getPraeferenzen()));
        profilKarte.removeAll();
        profilKarte.add(Anzeigebausteine.abschnittstitel("Profil"), profil);

        // Schritt 4 oder E1: Aufenthalte als Karten (neueste zuerst) oder der Hinweis, dass es keine gibt.
        // Jede Karte hat "Details" → AufenthaltDialog (Schritte 5 und 6).
        aufenthaltsliste.removeAll();
        aufenthaltsliste.add(Anzeigebausteine.abschnittstitel("Aufenthalte (" + aufenthalte.size() + ")"));
        if (aufenthalte.isEmpty()) {
            aufenthaltsliste.add(Anzeigebausteine.nebentext("Für diesen Gast liegt bisher kein Aufenthalt vor."));
        }
        for (Buchung buchung : aufenthalte) {
            String details = "bis " + buchung.getAbreise().format(Anzeigebausteine.KURZES_DATUM)
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte())
                    + " · " + Anzeigebausteine.preis(buchung.getGesamtpreis());
            aufenthaltsliste.add(aufenthaltKarte("Buchung " + buchung.getBuchungsNr(), details, buchung,
                    Anzeigebausteine.pfeilKnopf("Details", () -> new AufenthaltDialog(buchung).open())));
        }
        zeigeDetail(gast);
    }

    // Karte für einen Aufenthalt: Titel und Details, Anreise, Zimmer, Status und Knopf.
    private Card aufenthaltKarte(String titel, String details, Buchung buchung, Button knopf) {
        VerticalLayout zimmer = Anzeigebausteine.zweizeilig("Zimmer " + buchung.getZimmer().getZimmerNr(),
                buchung.getZimmer().getZimmerklasse().getBezeichnung() + ", "
                        + buchung.getZimmer().getBelegungsart().getBezeichnung(), "13em");
        return Anzeigebausteine.karte(titel, details,
                Anzeigebausteine.datumsBlock("Anreise", buchung.getAnreise(), LocalDate.now(), null),
                zimmer, statusKennzeichen(buchung), knopf);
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
}
