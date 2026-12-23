// Fynn
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.buchung.StorniereBuchung;
import com.hsbi.hotelverwaltung.buchung.Stornierung;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

// Seite "Buchung stornieren". Gehört zu UC10 StorniereBuchung.
// Die Seite prüft selbst keine Regeln, sondern fragt StorniereBuchung.
//
// Ablauf:
//   1. Buchung suchen und auswählen                 (Schritt 2 und 3)
//   2. Dialog mit den Buchungsdaten zur Bestätigung (Schritt 4)
//   3. "Ja, stornieren" → Erfolgsmeldung            (Schritt 5 und 6)
//      Der Gast bekommt eine Mail. Klappt die nicht, bleibt die Buchung trotzdem storniert.
//      "Abbrechen" → Buchung bleibt unverändert     (E1)
//
// @Route: Die Seite ist unter /buchungen/stornieren erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Buchungen stornieren.
@Route(value = "buchungen/stornieren", layout = MitarbeiterLayout.class)
@PageTitle("Buchung stornieren | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class BuchungStornierenView extends VerticalLayout {

    private final StorniereBuchung service;
    private final BuchungAuswahl auswahl;

    // Konstruktor: baut die Seite auf. Spring übergibt den Service automatisch.
    public BuchungStornierenView(StorniereBuchung service) {
        this.service = service;
        this.auswahl = new BuchungAuswahl(service::sucheBuchung, this::bestaetigungZeigen);
        add(new H2("Buchung stornieren"),
                new Paragraph("Stornieren lassen sich nur Buchungen mit dem Status „gebucht“."),
                auswahl);
    }

    // Schritt 4: Buchungsdaten zeigen und Bestätigung anfordern.
    private void bestaetigungZeigen(Buchung gewaehlt) {
        Buchung buchung;
        try {
            buchung = service.zeigeBuchungZurBestaetigung(gewaehlt.getBuchungsNr());
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
            auswahl.aktualisieren();
            return;
        }

        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Buchung Nr. " + buchung.getBuchungsNr() + " stornieren?");
        dialog.add(Anzeige.buchungsdetails(buchung));

        Button stornieren = new Button("Ja, stornieren", klick -> {
            dialog.close();
            stornieren(buchung);
        });
        stornieren.addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.ERROR);

        // E1: Der Mitarbeiter bricht ab, die Buchung bleibt unverändert.
        Button abbrechen = new Button("Abbrechen", klick -> {
            dialog.close();
            Anzeige.hinweis("Stornierung abgebrochen. Die Buchung bleibt unverändert.");
        });

        dialog.getFooter().add(abbrechen, stornieren);
        dialog.open();
    }

    // Schritt 5 und 6: stornieren, Zimmer ist damit wieder frei, Erfolg melden.
    // Ist die Mail an den Gast gescheitert, gibt es eine rote Meldung, damit der
    // Mitarbeiter den Gast anders informiert. Die Buchung ist trotzdem storniert.
    private void stornieren(Buchung buchung) {
        try {
            Stornierung ergebnis = service.storniere(buchung.getBuchungsNr());
            Buchung storniert = ergebnis.buchung();
            if (ergebnis.gastInformiert()) {
                Anzeige.erfolg("Buchung Nr. " + storniert.getBuchungsNr() + " ist storniert. Zimmer "
                        + storniert.getZimmer().getZimmerNr() + " ist vom "
                        + Anzeige.zeitraum(storniert.getAnreise(), storniert.getAbreise()) + " wieder frei. "
                        + "Der Gast wurde per E-Mail informiert.");
            } else {
                Anzeige.fehler("Buchung storniert, die E-Mail an den Gast konnte aber nicht verschickt werden.");
            }
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
        }
        auswahl.aktualisieren();
    }
}