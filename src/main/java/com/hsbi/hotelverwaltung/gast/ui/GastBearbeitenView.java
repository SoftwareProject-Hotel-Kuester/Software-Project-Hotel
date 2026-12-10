package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.gast.Gastaenderung;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

// Seite "Gästeprofil bearbeiten". Gehört zu UC12 BearbeiteGastprofil.
// Ablauf: Gast suchen (oder aus "Zuletzt geändert" wählen) → "Bearbeiten" → Daten ändern → speichern.
// Wie bei UC11 prüft die View selbst keine Regeln, sondern fragt den GastService.
//
// Aufbau (Design "Schlosspark", gleiche Bausteine wie Check-in und "Gästeprofil anlegen"):
//   Kopf: kleine goldene Überschrift "GÄSTE", Titel, kurze Anleitung
//   Bestätigung nach dem Speichern (anfangs versteckt)
//   Listenansicht:
//     Kennzahlen: Gäste gesamt, Mit Konto, Heute geändert
//     Gastsuche mit Trefferkarten        (Schritte 2 und 3, Baustein GastSuche)
//     Zuletzt geändert (nur bei leerer Suche), damit die Seite nie leer ist
//   Bearbeitungsbereich (Schritte 4 bis 7), statt der Listenansicht, sobald ein Gast gewählt ist:
//     "← Zurück zur Liste", Name als Überschrift, Formular in Abschnitten, Aktionsleiste
//
// @Route: Die Seite ist unter /gaeste/bearbeiten erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Gästeprofile bearbeiten.
@Route(value = "gaeste/bearbeiten", layout = MitarbeiterLayout.class)
@PageTitle("Gästeprofil bearbeiten | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class GastBearbeitenView extends VerticalLayout {

    // Wie viele Gäste die Liste "Zuletzt geändert" zeigt.
    private static final int ANZAHL_ZULETZT = 8;
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    // Der Service mit den Regeln aus UC11 und UC12.
    private final GastService gastService;

    // Bestätigung nach dem Speichern. Wird bei jedem Erfolg neu gefüllt.
    private final Card bestaetigung = new Card();

    // ---------- Listenansicht: Kennzahlen, Suche, Zuletzt geändert ----------
    private final VerticalLayout listenansicht = new VerticalLayout();
    private final VerticalLayout kennzahlen = new VerticalLayout();
    private final GastSuche gastSuche;
    private final VerticalLayout zuletztGeaendert = new VerticalLayout();

    // ---------- Bearbeitungsbereich ----------
    private final VerticalLayout bearbeitungsbereich = new VerticalLayout();
    private final H3 ueberschrift = new H3();
    private final Span unterzeile = new Span();
    private final GastFormular formular = new GastFormular();
    private final Paragraph kontoHinweis = new Paragraph(
            "Achtung: Dieser Gast hat ein Konto im Gästeportal. Die E-Mail-Adresse ist sein Login-Name. "
                    + "Bitte den Gast informieren, dass er sich künftig mit der neuen Adresse anmeldet.");

    // Der Gast, der gerade bearbeitet wird (null = noch keiner gewählt).
    private Gast ausgewaehlterGast;

    // Konstruktor: baut die Seite auf. Spring übergibt den GastService automatisch.
    // Bekommt: den GastService. Gibt nichts zurück.
    public GastBearbeitenView(GastService gastService) {
        this.gastService = gastService;

        // Die Suche meldet den gewählten Gast an gastAuswaehlen().
        this.gastSuche = new GastSuche(gastService, "Bearbeiten", gast -> gastAuswaehlen(gast));
        // Bei leerer Suche "Zuletzt geändert" zeigen, sonst nur die Treffer.
        gastSuche.beiNeuerSuche(() -> zuletztGeaendert.setVisible(gastSuche.istLeer()));

        bestaetigung.addClassName("aura-surface-solid");
        bestaetigung.setWidthFull();
        bestaetigung.setVisible(false);

        kennzahlen.setPadding(false);
        zuletztGeaendert.setPadding(false);
        listenansicht.setPadding(false);
        listenansicht.add(kennzahlen, gastSuche, zuletztGeaendert);

        add(Anzeigebausteine.seitenkopf("Gäste", new H2("Gästeprofil bearbeiten"),
                        "Gast suchen oder aus „Zuletzt geändert“ wählen und „Bearbeiten“ klicken. Felder mit * sind Pflicht."),
                bestaetigung, listenansicht, erstelleBearbeitungsbereich());
        uebersichtLaden();
    }

    // ---------- Aufbau der Seite ----------

    // Bereich mit "Zurück", Name, Formular, Hinweis und Aktionsleiste.
    // Bekommt nichts. Gibt zurück: den Bereich (anfangs versteckt).
    private VerticalLayout erstelleBearbeitungsbereich() {
        kontoHinweis.addClassName("warntext");
        kontoHinweis.setVisible(false);

        // Bei jeder Änderung im E-Mail-Feld prüfen, ob der Hinweis gezeigt werden muss.
        formular.beiEmailAenderung(() -> kontoHinweisAktualisieren());

        Button zurueck = new Button("Zurück zur Liste", VaadinIcon.ARROW_LEFT.create(), event -> zurueckZurListe());
        zurueck.addThemeVariants(ButtonVariant.TERTIARY);

        Button speichern = new Button("Änderungen speichern", VaadinIcon.CHECK.create(), event -> speichern());
        speichern.addThemeVariants(ButtonVariant.PRIMARY);
        Button verwerfen = new Button("Verwerfen", event -> verwerfen());
        verwerfen.addThemeVariants(ButtonVariant.TERTIARY);

        // Aktionsleiste: "Verwerfen" links, "Speichern" rechts, wie man es aus anderen Programmen kennt.
        HorizontalLayout aktionsleiste = new HorizontalLayout(verwerfen, speichern);
        aktionsleiste.setWidthFull();
        aktionsleiste.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        // Name als Überschrift, Gastnummer und Konto grau darunter.
        ueberschrift.getStyle().set("margin", "0");
        unterzeile.addClassName("nebentext");
        VerticalLayout kopfDesGastes = new VerticalLayout(ueberschrift, unterzeile);
        kopfDesGastes.setPadding(false);
        kopfDesGastes.setSpacing(false);

        bearbeitungsbereich.add(zurueck, kopfDesGastes, formular.inAbschnitten(), kontoHinweis, aktionsleiste);
        bearbeitungsbereich.setPadding(false);
        bearbeitungsbereich.setVisible(false);
        return bearbeitungsbereich;
    }

    // Lädt Kennzahlen und die Liste "Zuletzt geändert" neu.
    private void uebersichtLaden() {
        LocalDate heute = LocalDate.now();
        kennzahlen.removeAll();
        kennzahlen.add(Anzeigebausteine.kennzahlenzeile(
                Anzeigebausteine.kennzahl("Gäste gesamt", gastService.anzahlGaeste()),
                Anzeigebausteine.kennzahl("Mit Konto", gastService.anzahlMitKonto()),
                Anzeigebausteine.kennzahl("Heute geändert", gastService.anzahlHeuteGeaendert(heute))));

        zuletztGeaendert.removeAll();
        zuletztGeaendert.add(Anzeigebausteine.abschnittstitel("Zuletzt geändert"));
        List<Gastaenderung> aenderungen = gastService.zuletztGeaendert(ANZAHL_ZULETZT);
        if (aenderungen.isEmpty()) {
            Paragraph leer = new Paragraph("Noch keine Änderungen gespeichert.");
            leer.addClassName("nebentext");
            zuletztGeaendert.add(leer);
        }
        for (Gastaenderung aenderung : aenderungen) {
            Gast gast = aenderung.getGast();
            // Datumsblock wie beim Check-in: "GEÄNDERT · Do, 10.12. · heute · 10:24 Uhr".
            VerticalLayout wann = Anzeigebausteine.datumsBlock("Geändert", aenderung.getZeitpunkt().toLocalDate(),
                    heute, aenderung.getZeitpunkt().format(UHRZEIT) + " Uhr");
            String details = "Gastnr. " + gast.getGastNr() + " · " + aenderung.getArt().getBezeichnung()
                    + " von " + aenderung.getGeaendertVon();
            zuletztGeaendert.add(GastSuche.gastKarte(gast, details, wann, "Bearbeiten", () -> gastAuswaehlen(gast)));
        }
        zuletztGeaendert.setVisible(gastSuche.istLeer());
    }

    // ---------- Ablauf ----------

    // Der Mitarbeiter hat bei einem Gast "Bearbeiten" geklickt (UC12 Schritt 4).
    // Der Gast wird neu geladen, damit die Maske den aktuellen Stand zeigt.
    // Bekommt: den gewählten Gast. Gibt nichts zurück.
    private void gastAuswaehlen(Gast gast) {
        try {
            ausgewaehlterGast = gastService.ladeGast(gast.getGastNr());
        } catch (IllegalArgumentException fehler) {
            // Kann passieren, wenn der Gast inzwischen gelöscht wurde.
            zeigeFehler(fehler.getMessage());
            return;
        }
        maskeMitAusgewaehltemGastFuellen();
        bestaetigung.setVisible(false);
        listenansicht.setVisible(false);
        bearbeitungsbereich.setVisible(true);
    }

    // Klick auf "Änderungen speichern" (UC12 Schritte 5 bis 7).
    // Bekommt nichts. Gibt nichts zurück.
    private void speichern() {
        GastDaten daten = formular.leseEingaben();
        int gastNr = ausgewaehlterGast.getGastNr();

        // Schritt 5: Eingaben prüfen (dieselben Regeln wie UC11). Fehler → Meldung, Eingaben bleiben stehen.
        try {
            gastService.pruefeEingaben(daten);
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }

        // Schritt 6: Gehört die E-Mail einem anderen Benutzer? → E1, Dialog mit dem anderen Profil.
        Optional<Benutzer> andererBenutzer = gastService.findeAnderenBenutzerMitEmail(gastNr, daten.email());
        if (andererBenutzer.isPresent()) {
            EmailVergebenDialog dialog = new EmailVergebenDialog(andererBenutzer.get(), () -> verwerfen());
            dialog.open();
            return;
        }

        // Schritt 7: Speichern (wird im Änderungsprotokoll vermerkt), dann zurück zur Liste mit Bestätigung.
        try {
            Gast gespeichert = gastService.gastprofilBearbeiten(gastNr, daten);
            zurueckZurListe();
            gastSuche.zuruecksetzen();
            uebersichtLaden();
            zeigeBestaetigung(gespeichert);
        } catch (IllegalArgumentException fehler) {
            // Eingaben bleiben stehen, damit der Mitarbeiter sie korrigieren kann.
            zeigeFehler(fehler.getMessage());
        }
    }

    // Klick auf "Verwerfen" oder "Änderung verwerfen" im E1-Dialog.
    // Lädt den gespeicherten Stand neu, alle Eingaben seit dem letzten Speichern gehen verloren.
    // Bekommt nichts. Gibt nichts zurück.
    private void verwerfen() {
        ausgewaehlterGast = gastService.ladeGast(ausgewaehlterGast.getGastNr());
        maskeMitAusgewaehltemGastFuellen();
        Notification.show("Änderungen verworfen.", 3000, Notification.Position.BOTTOM_START);
    }

    // "Zurück zur Liste": Bearbeitungsbereich schließen, nichts speichern.
    private void zurueckZurListe() {
        ausgewaehlterGast = null;
        bearbeitungsbereich.setVisible(false);
        listenansicht.setVisible(true);
    }

    // ---------- Hilfsmethoden ----------

    // Zeigt den ausgewählten Gast im Bearbeitungsbereich an.
    // Bekommt nichts. Gibt nichts zurück.
    private void maskeMitAusgewaehltemGastFuellen() {
        String konto = ausgewaehlterGast.isHatKonto() ? "mit Konto im Gästeportal" : "ohne Konto im Gästeportal";
        ueberschrift.setText(ausgewaehlterGast.getVollerName());
        unterzeile.setText("Gastnummer " + ausgewaehlterGast.getGastNr() + " · " + konto);
        formular.fuelleMit(ausgewaehlterGast);
        kontoHinweisAktualisieren();
    }

    // Zeigt den Hinweis nur, wenn der Gast ein Konto hat UND die E-Mail gerade geändert wird.
    // Bei Gästen ohne Konto ist die E-Mail nur eine Kontaktadresse, dann gibt es keinen Hinweis.
    // Bekommt nichts. Gibt nichts zurück.
    private void kontoHinweisAktualisieren() {
        if (ausgewaehlterGast == null) {
            kontoHinweis.setVisible(false);
            return;
        }
        boolean emailGeaendert = !formular.getEmail().trim().equalsIgnoreCase(ausgewaehlterGast.getEmail());
        kontoHinweis.setVisible(ausgewaehlterGast.isHatKonto() && emailGeaendert);
    }

    // Bestätigungskarte oben nach dem Speichern (UC12 Schritt 7), die Seite scrollt dorthin.
    // Zwei Wege weiter: den nächsten Gast bearbeiten oder in die Aufenthaltshistorie wechseln.
    // Bekommt: den gespeicherten Gast. Gibt nichts zurück.
    private void zeigeBestaetigung(Gast gast) {
        H4 titel = new H4("✓ Änderungen für " + gast.getVollerName() + " gespeichert");
        titel.getStyle().set("margin", "0");
        Span nummer = new Span("Gastnummer " + gast.getGastNr());
        nummer.addClassName("nebentext");

        Button weiterer = new Button("Weiteren Gast bearbeiten", event -> bestaetigung.setVisible(false));
        Button historie = new Button("Zur Aufenthaltshistorie", event -> UI.getCurrent().navigate(AufenthaltshistorieView.class));
        historie.addThemeVariants(ButtonVariant.TERTIARY);

        bestaetigung.removeAll();
        bestaetigung.add(titel, nummer, new HorizontalLayout(weiterer, historie));
        bestaetigung.setVisible(true);
        bestaetigung.scrollIntoView();
    }

    // Rote Meldung in der Mitte, bleibt etwas länger stehen.
    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}
