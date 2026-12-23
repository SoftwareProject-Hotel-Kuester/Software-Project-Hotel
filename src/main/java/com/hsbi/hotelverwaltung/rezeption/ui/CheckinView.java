// Ben
package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.buchung.ui.BuchungErfassenView;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckinService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.List;

// Seite "Check-in". Gehört zu UC22 FühreCheckInDurch.
// Der Aufbau (Kennzahlen, Suche, Reiter, Karten) kommt aus RezeptionsSeite. Hier steht nur:
//   - Kennzahlen: Anreisen heute, Zimmer bereit, Verspätet
//   - Zusatzknopf "Neue Buchung erfassen" für Gäste ohne Buchung (E2 → UC08)
//   - Reiter: Heute / Verspätet / Demnächst (Demnächst nur zur Info, ohne Knopf)
//   - Karte: Anreise, Zimmerstatus und Knopf "Check-in" bzw. "Ersatzzimmer" (Schritt 3 bis 5, E1)
// Die View prüft selbst keine Regeln, sie fragt den CheckinService.
//
// @Route: Die Seite ist unter /rezeption/checkin erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen einchecken.
@Route(value = "rezeption/checkin", layout = MitarbeiterLayout.class)
@PageTitle("Check-in | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckinView extends RezeptionsSeite {

    // Wie viele Tage voraus der Reiter "Demnächst" zeigt.
    private static final int VORSCHAU_TAGE = 2;

    // Reiter-Nummern (Reihenfolge wie im Konstruktor).
    private static final int DEMNAECHST = 2;

    private final CheckinService checkinService;

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckinService automatisch.
    public CheckinView(CheckinService checkinService) {
        super("Check-in",
                "Gast ohne Buchung? Erst über „Neue Buchung erfassen“ eine Buchung ab heute anlegen. "
                        + "Danach erscheint er hier unter „Heute“ und kann eingecheckt werden.",
                neueBuchungKnopf(),
                new String[] {"Heute", "Verspätet", "Demnächst"},
                new String[] {"Heute reist niemand (mehr) an.", "Keine verspäteten Anreisen.",
                        "In den nächsten " + VORSCHAU_TAGE + " Tagen reist niemand an."});
        this.checkinService = checkinService;
        datenLaden();
    }

    // E2: Knopf "Neue Buchung erfassen" → Buchungsmaske (UC08).
    private static Button neueBuchungKnopf() {
        Button neueBuchung = new Button("Neue Buchung erfassen", VaadinIcon.PLUS.create(),
                event -> UI.getCurrent().navigate(BuchungErfassenView.class));
        neueBuchung.addThemeVariants(ButtonVariant.PRIMARY);
        neueBuchung.setTooltipText("Für Gäste ohne Buchung, z. B. spontan an der Rezeption");
        return neueBuchung;
    }

    // Lädt alle Anreisen neu: heute anreisend, verspätet (Anreise vorbei) und demnächst.
    @Override
    protected void datenLaden() {
        LocalDate heute = LocalDate.now();
        List<Buchung> anreisen = checkinService.ladeAnreisen(heute);
        List<Buchung> verspaetet = anreisen.stream().filter(b -> b.getAnreise().isBefore(heute)).toList();
        List<Buchung> anreiseHeute = anreisen.stream().filter(b -> !b.getAnreise().isBefore(heute)).toList();
        long bereit = anreisen.stream().filter(b -> checkinService.istBezugsfertig(b.getZimmer())).count();

        zeigeKennzahlen(
                Anzeigebausteine.kennzahl("Anreisen heute", anreiseHeute.size()),
                Anzeigebausteine.kennzahl("Zimmer bereit", bereit),
                Anzeigebausteine.kennzahl("Verspätet", verspaetet.size()));
        zeigeReiter(anreiseHeute, verspaetet, checkinService.ladeKommendeAnreisen(heute, VORSCHAU_TAGE));
    }

    // Karte mit Anreise, Zimmerstatus und Knopf. Im Reiter "Demnächst" nur zur Info, ohne Knopf.
    @Override
    protected Card karte(Buchung buchung, int reiterNr, LocalDate heute) {
        // Die Anreise steht groß im Datumsblock, hier nur noch Abreise und Nächte.
        String details = "Buchung " + buchung.getBuchungsNr() + " · bis "
                + buchung.getAbreise().format(Anzeigebausteine.KURZES_DATUM)
                + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte());
        Component anreise = Anzeigebausteine.datumsBlock("Anreise", buchung.getAnreise(), heute, null);
        if (reiterNr == DEMNAECHST) {
            return gastKarte(buchung, details, anreise, Anzeigebausteine.status("ab Anreisetag", Anzeigebausteine.NEUTRAL), null);
        }
        // Expliziter Knopf pro Gast: "Check-in" bei bereitem Zimmer, sonst "Ersatzzimmer" (E1).
        // Beide öffnen zuerst den Dialog zum Abgleichen der Gästedaten (Schritt 3).
        Button knopf = checkinService.istBezugsfertig(buchung.getZimmer())
                ? Anzeigebausteine.pfeilKnopf("Check-in", () -> dialogOeffnen(buchung))
                : new Button("Ersatzzimmer", event -> dialogOeffnen(buchung));
        return gastKarte(buchung, details, anreise, zimmerStatus(buchung.getZimmer()), knopf);
    }

    // Einheitliche Statusanzeige für das gebuchte Zimmer. Der genaue Grund (z. B. Sperrgrund) steht im Tooltip.
    private Badge zimmerStatus(Zimmer zimmer) {
        if (checkinService.istBezugsfertig(zimmer)) {
            return Anzeigebausteine.status("✓ Bereit", Anzeigebausteine.GRUEN);
        }
        Badge badge;
        if (zimmer.istGesperrt()) {
            badge = Anzeigebausteine.status("Gesperrt", Anzeigebausteine.ROT);
        } else if (zimmer.istBelegt()) {
            badge = Anzeigebausteine.status("Belegt", Anzeigebausteine.ROT);
        } else {
            badge = Anzeigebausteine.status("Reinigung offen", Anzeigebausteine.ORANGE);
        }
        badge.getElement().setAttribute("title", "Zimmer " + zimmer.getZimmerNr() + " ist "
                + checkinService.grundNichtBezugsfertig(zimmer));
        return badge;
    }

    // Schritt 3: Bestätigungsdialog für die gewählte Buchung.
    // Die Buchung wird neu geladen, damit Gast- und Zimmerdaten aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkinService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            Anzeigebausteine.meldeFehler(fehler.getMessage());
            datenLaden();
            return;
        }
        new CheckinDialog(buchung, checkinService.istBezugsfertig(buchung.getZimmer()),
                checkinService.grundNichtBezugsfertig(buchung.getZimmer()),
                () -> einchecken(buchung, null),
                () -> ersatzzimmerAnbieten(buchung)).open();
    }

    // E1: Ersatzzimmer anbieten (Schritt 5 und 6).
    private void ersatzzimmerAnbieten(Buchung buchung) {
        List<Zimmer> ersatz = checkinService.findeErsatzzimmer(buchung.getBuchungsNr(), LocalDate.now());
        new ErsatzzimmerDialog(buchung, ersatz, zimmer -> einchecken(buchung, zimmer)).open();
    }

    // Schritt 5 bzw. E1 Schritt 7: Check-in durchführen und die Zimmernummer melden.
    // ersatzzimmer = null → gebuchtes Zimmer.
    private void einchecken(Buchung buchung, Zimmer ersatzzimmer) {
        try {
            Buchung eingecheckt = checkinService.einchecken(buchung.getBuchungsNr(), ersatzzimmer, LocalDate.now());
            Anzeigebausteine.meldeErfolg(eingecheckt.getGast().getVollerName() + " ist eingecheckt. Zimmer "
                    + eingecheckt.getZimmer().getZimmerNr());
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // Nichts wurde gespeichert (Transaktion). Meldung zeigen.
            Anzeigebausteine.meldeFehler(fehler.getMessage());
        }
        datenLaden();
    }
}
