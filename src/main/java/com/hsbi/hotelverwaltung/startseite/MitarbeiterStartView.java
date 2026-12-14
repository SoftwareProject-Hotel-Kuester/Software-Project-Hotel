// Philipp Fast
package com.hsbi.hotelverwaltung.startseite;

import com.hsbi.hotelverwaltung.rezeption.ui.CheckinView;
import com.hsbi.hotelverwaltung.rezeption.ui.CheckoutView;
import com.hsbi.hotelverwaltung.belegung.BelegungsuebersichtView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungAendernView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungErfassenView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungStornierenView;
import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.gast.ui.GastAnlegenView;
import com.hsbi.hotelverwaltung.gast.ui.GastBearbeitenView;
import com.hsbi.hotelverwaltung.kosten.KostenView;
import com.hsbi.hotelverwaltung.gast.ui.AufenthaltshistorieView;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitView;
import com.hsbi.hotelverwaltung.preis.PreisverwaltungView;
import com.hsbi.hotelverwaltung.statistik.StatistikView;
import com.hsbi.hotelverwaltung.zimmer.ZimmerverwaltungView;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerstatusView;
import com.hsbi.hotelverwaltung.mitarbeiter.MitarbeiterView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Startseite für Mitarbeiter und Hotelleitung. Von hier aus erreicht man die
 * Funktionen des Hauses. Die Kachel "Zimmerverwaltung" sehen nur Hotelleitung.
 */
@Route(value = "uebersicht", layout = MitarbeiterLayout.class)
@PageTitle("Übersicht | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class MitarbeiterStartView extends VerticalLayout {

    public MitarbeiterStartView(AuthenticationContext authContext,
                                BenutzerRepository benutzerRepository) {

        // Vorname der angemeldeten Person für die Begrüßung.
        String vorname = authContext.getPrincipalName()
                .flatMap(benutzerRepository::findByEmailIgnoreCase)
                .map(Benutzer::getVorname)
                .orElse("");

        String heute = LocalDate.now().format(
                DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN));

        // Die Gruppen und ihre Reihenfolge entsprechen dem Menü in der Seitenleiste.
        // Seite null bedeutet: gibt es noch nicht, die Kachel wird grau.
        Div inhalt = new Div();
        inhalt.addClassName("kachel-gruppen");

        inhalt.add(gruppe("Rezeption",
                new Kachel("Check-in", "Ankommende Gäste einchecken.", CheckinView.class),
                new Kachel("Check-out", "Abreisende Gäste auschecken.", CheckoutView.class)));

        inhalt.add(gruppe("Buchungen",
                new Kachel("Verfügbarkeit prüfen", "Freie Zimmer für einen Zeitraum suchen.",
                        VerfuegbarkeitView.class),
                new Kachel("Neue Buchung", "Eine Buchung für einen Gast anlegen.", BuchungErfassenView.class),
                new Kachel("Buchung ändern", "Zeitraum oder Zimmer einer Buchung ändern.", BuchungAendernView.class),
                new Kachel("Buchung stornieren", "Eine Buchung stornieren und das Zimmer freigeben.",
                        BuchungStornierenView.class),
                new Kachel("Belegungsübersicht", "Belegungskalender aller Zimmer ansehen.",
                        BelegungsuebersichtView.class)));

        inhalt.add(gruppe("Gäste",
                new Kachel("Gast anlegen", "Ein Gästeprofil neu erfassen.", GastAnlegenView.class),
                new Kachel("Gast bearbeiten", "Ein Gästeprofil suchen und ändern.", GastBearbeitenView.class),
                new Kachel("Aufenthaltshistorie", "Frühere Aufenthalte eines Gastes ansehen.", AufenthaltshistorieView.class)));

        inhalt.add(gruppe("Zimmer & Reinigung",
                new Kachel("Zimmerstatus", "Belegung, Reinigung und Sperren der Zimmer.",
                        ZimmerstatusView.class)));

        // Nur für die Hotelleitung sichtbar.
        if (authContext.hasRole("HOTELLEITUNG")) {
            inhalt.add(gruppe("Verwaltung",
                    new Kachel("Zimmerverwaltung", "Zimmer anlegen, ändern und löschen.",
                            ZimmerverwaltungView.class),
                    new Kachel("Preise", "Nachtpreise je Klasse und Belegungsart pflegen.",
                            PreisverwaltungView.class),
                    new Kachel("Kosten", "Kosten für einen Zeitraum berechnen und erfassen.",
                            KostenView.class),
                    new Kachel("Mitarbeiter & Rollen", "Mitarbeiter und ihre Rollen verwalten.", MitarbeiterView.class),
                    new Kachel("Statistik & Export", "Gäste, Auslastung, Umsatz und Kosten auswerten.",
                            StatistikView.class)));
        }

        // Begrüßung auf dem Foto der Sparrenburg (Klasse "begruessung" aus styles.css, Design "Schlosspark").
        Div begruessung = new Div(new H2("Willkommen, " + vorname + "!"), new Paragraph(heute));
        begruessung.addClassName("begruessung");
        add(begruessung, inhalt);
    }

    // Eine Gruppe: Überschrift und darunter das Raster mit den Kacheln.
    private Div gruppe(String titel, Kachel... kacheln) {
        Div raster = new Div();
        raster.addClassName("kachel-raster");
        raster.add(kacheln);

        Div gruppe = new Div(new H3(titel), raster);
        gruppe.addClassName("kachel-gruppe");
        return gruppe;
    }
}