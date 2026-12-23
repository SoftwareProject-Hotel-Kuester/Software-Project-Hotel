// Ben
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.gast.Gastaenderung;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Seite "Gästeprofil bearbeiten". Gehört zu UC12 BearbeiteGastprofil.
// Ablauf: Gast suchen (oder aus "Zuletzt geändert" wählen) → "Bearbeiten" → Daten ändern → speichern.
// Wie bei UC11 prüft die View selbst keine Regeln, sondern fragt den GastService.
//
// Aufbau: Kopf, Suche und Detailbereich kommen aus GastSeite (gemeinsam mit der Aufenthaltshistorie).
// Hier steht nur, was zu UC12 gehört:
//   Bestätigung nach dem Speichern (anfangs versteckt)
//   Kennzahlen: Gäste gesamt, Mit Konto, Heute geändert
//   Startliste "Zuletzt geändert" aus dem Änderungsprotokoll
//   Detailbereich (Schritte 4 bis 7): Formular in Abschnitten, Konto-Hinweis, Aktionsleiste
//
// @Route: Die Seite ist unter /gaeste/bearbeiten erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Gästeprofile bearbeiten.
@Route(value = "gaeste/bearbeiten", layout = MitarbeiterLayout.class)
@PageTitle("Gästeprofil bearbeiten | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class GastBearbeitenView extends GastSeite {

    // Wie viele Gäste die Liste "Zuletzt geändert" zeigt.
    private static final int ANZAHL_ZULETZT = 8;
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    // Der Service mit den Regeln aus UC11 und UC12.
    private final GastService gastService;

    // Bestätigung nach dem Speichern. Wird bei jedem Erfolg neu gefüllt.
    private final Card bestaetigung = Anzeigebausteine.helleKarte();

    private final GastFormular formular = new GastFormular();
    private final Paragraph kontoHinweis = new Paragraph(
            "Achtung: Dieser Gast hat ein Konto im Gästeportal. Die E-Mail-Adresse ist sein Login-Name. "
                    + "Bitte den Gast informieren, dass er sich künftig mit der neuen Adresse anmeldet.");

    // Der Gast, der gerade bearbeitet wird.
    private Gast ausgewaehlterGast;

    // Konstruktor: baut die Seite auf. Spring übergibt den GastService automatisch.
    public GastBearbeitenView(GastService gastService) {
        super(gastService, "Gästeprofil bearbeiten",
                "Gast suchen oder aus „Zuletzt geändert“ wählen und „Bearbeiten“ klicken. Felder mit * sind Pflicht.",
                "Bearbeiten");
        this.gastService = gastService;

        bestaetigung.setWidthFull();
        bestaetigung.setVisible(false);
        // Direkt unter den Kopf, über die Liste.
        addComponentAtIndex(1, bestaetigung);

        kontoHinweis.addClassName("warntext");
        kontoHinweis.setVisible(false);
        // Bei jeder Änderung im E-Mail-Feld prüfen, ob der Hinweis gezeigt werden muss.
        formular.beiEmailAenderung(() -> kontoHinweisAktualisieren());

        Button speichern = new Button("Änderungen speichern", VaadinIcon.CHECK.create(), event -> speichern());
        speichern.addThemeVariants(ButtonVariant.PRIMARY);
        Button verwerfen = Anzeigebausteine.knopf("Verwerfen", ButtonVariant.TERTIARY, () -> verwerfen());
        // Aktionsleiste: "Verwerfen" links, "Speichern" rechts, wie man es aus anderen Programmen kennt.
        HorizontalLayout aktionsleiste = new HorizontalLayout(verwerfen, speichern);
        aktionsleiste.setWidthFull();
        aktionsleiste.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        detailInhalt(formular.inAbschnitten(), kontoHinweis, aktionsleiste);
        uebersichtLaden();
    }

    // Lädt Kennzahlen und die Liste "Zuletzt geändert" neu.
    private void uebersichtLaden() {
        LocalDate heute = LocalDate.now();
        zeigeKennzahlen(
                Anzeigebausteine.kennzahl("Gäste gesamt", gastService.anzahlGaeste()),
                Anzeigebausteine.kennzahl("Mit Konto", gastService.anzahlMitKonto()),
                Anzeigebausteine.kennzahl("Heute geändert", gastService.anzahlHeuteGeaendert(heute)));

        List<Card> karten = new ArrayList<>();
        for (Gastaenderung aenderung : gastService.zuletztGeaendert(ANZAHL_ZULETZT)) {
            Gast gast = aenderung.getGast();
            // Datumsblock wie beim Check-in: "GEÄNDERT · Do, 10.12. · heute · 10:24 Uhr".
            String details = "Gastnr. " + gast.getGastNr() + " · " + aenderung.getArt().getBezeichnung()
                    + " von " + aenderung.getGeaendertVon();
            karten.add(GastSuche.gastKarte(gast, details,
                    Anzeigebausteine.datumsBlock("Geändert", aenderung.getZeitpunkt().toLocalDate(), heute,
                            aenderung.getZeitpunkt().format(UHRZEIT) + " Uhr"),
                    "Bearbeiten", () -> gastAuswaehlen(gast)));
        }
        zeigeStartliste("Zuletzt geändert", "Noch keine Änderungen gespeichert.", karten);
    }

    // Der Mitarbeiter hat bei einem Gast "Bearbeiten" geklickt (UC12 Schritt 4).
    // Der Gast wird neu geladen, damit die Maske den aktuellen Stand zeigt.
    @Override
    protected void gastAuswaehlen(Gast gast) {
        try {
            ausgewaehlterGast = gastService.ladeGast(gast.getGastNr());
        } catch (IllegalArgumentException fehler) {
            // Kann passieren, wenn der Gast inzwischen gelöscht wurde.
            Anzeigebausteine.meldeFehler(fehler.getMessage());
            return;
        }
        maskeFuellen();
        bestaetigung.setVisible(false);
        zeigeDetail(ausgewaehlterGast);
    }

    // Klick auf "Änderungen speichern" (UC12 Schritte 5 bis 7).
    private void speichern() {
        GastDaten daten = formular.leseEingaben();
        int gastNr = ausgewaehlterGast.getGastNr();

        // Schritt 5: Eingaben prüfen (dieselben Regeln wie UC11). Fehler → Meldung, Eingaben bleiben stehen.
        try {
            gastService.pruefeEingaben(daten);
        } catch (IllegalArgumentException fehler) {
            Anzeigebausteine.meldeFehler(fehler.getMessage());
            return;
        }

        // Schritt 6: Gehört die E-Mail einem anderen Benutzer? → E1, Dialog mit dem anderen Profil.
        Optional<Benutzer> andererBenutzer = gastService.findeAnderenBenutzerMitEmail(gastNr, daten.email());
        if (andererBenutzer.isPresent()) {
            new EmailVergebenDialog(andererBenutzer.get(), () -> verwerfen()).open();
            return;
        }

        // Schritt 7: Speichern (wird im Änderungsprotokoll vermerkt), dann zurück zur Liste mit Bestätigung.
        try {
            Gast gespeichert = gastService.gastprofilBearbeiten(gastNr, daten);
            zurueckZurListe();
            gastSuche.zuruecksetzen();
            uebersichtLaden();
            Anzeigebausteine.zeigeBestaetigung(bestaetigung, "✓ Änderungen für " + gespeichert.getVollerName()
                    + " gespeichert", gespeichert, "Weiteren Gast bearbeiten");
        } catch (IllegalArgumentException fehler) {
            // Eingaben bleiben stehen, damit der Mitarbeiter sie korrigieren kann.
            Anzeigebausteine.meldeFehler(fehler.getMessage());
        }
    }

    // Klick auf "Verwerfen" oder "Änderung verwerfen" im E1-Dialog.
    // Lädt den gespeicherten Stand neu, alle Eingaben seit dem letzten Speichern gehen verloren.
    private void verwerfen() {
        ausgewaehlterGast = gastService.ladeGast(ausgewaehlterGast.getGastNr());
        maskeFuellen();
        Notification.show("Änderungen verworfen.", 3000, Notification.Position.BOTTOM_START);
    }

    // Füllt das Formular mit dem ausgewählten Gast.
    private void maskeFuellen() {
        formular.fuelleMit(ausgewaehlterGast);
        kontoHinweisAktualisieren();
    }

    // Zeigt den Hinweis nur, wenn der Gast ein Konto hat UND die E-Mail gerade geändert wird.
    // Bei Gästen ohne Konto ist die E-Mail nur eine Kontaktadresse, dann gibt es keinen Hinweis.
    private void kontoHinweisAktualisieren() {
        boolean emailGeaendert = ausgewaehlterGast != null
                && !formular.getEmail().trim().equalsIgnoreCase(ausgewaehlterGast.getEmail());
        kontoHinweis.setVisible(emailGeaendert && ausgewaehlterGast.isHatKonto());
    }
}
