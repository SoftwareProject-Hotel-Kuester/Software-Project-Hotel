// Ben
package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckoutService;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

// Seite "Check-out". Gehört zu UC23 FühreCheckOutDurch.
// Der Aufbau (Kennzahlen, Suche, Reiter, Karten) kommt aus RezeptionsSeite, wie beim Check-in. Hier steht nur:
//   - Kennzahlen: Abreisen heute, Überfällig, Eingecheckt
//   - Reiter: Heute / Überfällig / Später (Später = Check-out nur als vorzeitige Abreise, E1)
//   - Karte: Abreise, Status und Knopf "Check-out" → CheckoutDialog (Schritt 4 bis 6)
// Die View prüft selbst keine Regeln, sie fragt den CheckoutService.
//
// @Route: Die Seite ist unter /rezeption/checkout erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen auschecken.
@Route(value = "rezeption/checkout", layout = MitarbeiterLayout.class)
@PageTitle("Check-out | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckoutView extends RezeptionsSeite {

    private final CheckoutService checkoutService;

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckoutService automatisch.
    public CheckoutView(CheckoutService checkoutService) {
        super("Check-out",
                "Reist ein Gast früher ab als gebucht, steht er unter „Später“. "
                        + "Beim Check-out wird sein Aufenthalt dann auf heute verkürzt und der Preis neu berechnet.",
                null,
                new String[] {"Heute", "Überfällig", "Später"},
                new String[] {"Heute reist planmäßig niemand ab.", "Keine überfälligen Gäste.", "Kein Gast reist später ab."});
        this.checkoutService = checkoutService;
        datenLaden();
    }

    // Lädt alle eingecheckten Gäste neu und verteilt sie: überfällig, später (E1) oder heute.
    @Override
    protected void datenLaden() {
        LocalDate heute = LocalDate.now();
        List<Buchung> eingecheckt = checkoutService.ladeEingecheckte();
        List<Buchung> ueberfaellig = eingecheckt.stream().filter(b -> checkoutService.istUeberfaellig(b, heute)).toList();
        List<Buchung> spaeter = eingecheckt.stream().filter(b -> checkoutService.reistFrueherAb(b, heute)).toList();
        List<Buchung> abreiseHeute = eingecheckt.stream()
                .filter(b -> !checkoutService.istUeberfaellig(b, heute) && !checkoutService.reistFrueherAb(b, heute)).toList();

        zeigeKennzahlen(
                Anzeigebausteine.kennzahl("Abreisen heute", abreiseHeute.size()),
                Anzeigebausteine.kennzahl("Überfällig", ueberfaellig.size()),
                Anzeigebausteine.kennzahl("Eingecheckt", eingecheckt.size()));
        zeigeReiter(abreiseHeute, ueberfaellig, spaeter);
    }

    // Karte mit Abreise, Status und Knopf "Check-out".
    @Override
    protected Card karte(Buchung buchung, int reiterNr, LocalDate heute) {
        // Die Abreise steht groß im Datumsblock, hier nur noch Anreise, Nächte und Preis.
        String details = "Buchung " + buchung.getBuchungsNr() + " · seit "
                + buchung.getAnreise().format(Anzeigebausteine.KURZES_DATUM)
                + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte())
                + " · " + Anzeigebausteine.preis(buchung.getGesamtpreis());
        return gastKarte(buchung, details, Anzeigebausteine.datumsBlock("Abreise", buchung.getAbreise(), heute, null),
                abreiseStatus(buchung, heute), Anzeigebausteine.pfeilKnopf("Check-out", () -> dialogOeffnen(buchung)));
    }

    // Einheitliche Statusanzeige zur Abreise: rot = überfällig, grün = heute, blau = vorzeitig (E1).
    private Badge abreiseStatus(Buchung buchung, LocalDate heute) {
        if (checkoutService.istUeberfaellig(buchung, heute)) {
            long tageZuSpaet = ChronoUnit.DAYS.between(buchung.getAbreise(), heute);
            return Anzeigebausteine.status("Überfällig · " + (tageZuSpaet == 1 ? "1 Tag" : tageZuSpaet + " Tage"),
                    Anzeigebausteine.ROT);
        }
        if (checkoutService.reistFrueherAb(buchung, heute)) {
            return Anzeigebausteine.status("Vorzeitig", Anzeigebausteine.BLAU);
        }
        return Anzeigebausteine.status("Abreise heute", Anzeigebausteine.GRUEN);
    }

    // Schritt 3 und 4: Aufenthaltsübersicht für die gewählte Buchung.
    // Die Buchung wird neu geladen, damit Zeitraum und Preis aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkoutService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            Anzeigebausteine.meldeFehler(fehler.getMessage());
            datenLaden();
            return;
        }
        LocalDate heute = LocalDate.now();
        new CheckoutDialog(buchung, heute,
                checkoutService.reistFrueherAb(buchung, heute),
                checkoutService.istUeberfaellig(buchung, heute),
                () -> checkoutService.berechneVerkuerztenPreis(buchung, heute),
                verkuerzen -> auschecken(buchung, verkuerzen)).open();
    }

    // Schritt 5 und 6 bzw. E1: Check-out durchführen und Ergebnis melden.
    private void auschecken(Buchung buchung, boolean verkuerzen) {
        try {
            Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), verkuerzen, LocalDate.now());
            String text = ausgecheckt.getGast().getVollerName() + " ist ausgecheckt.";
            if (!ausgecheckt.getZimmer().istBelegt()) {
                text += " Zimmer " + ausgecheckt.getZimmer().getZimmerNr() + " ist jetzt „zu reinigen“.";
            }
            if (verkuerzen) {
                text += " Neuer Gesamtpreis: " + Anzeigebausteine.preis(ausgecheckt.getGesamtpreis()) + ".";
            }
            Anzeigebausteine.meldeErfolg(text);
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // Nichts wurde gespeichert (Transaktion). Meldung zeigen.
            Anzeigebausteine.meldeFehler(fehler.getMessage());
        }
        datenLaden();
    }
}
