package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H2;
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

import java.util.List;

// Maske "Gästeprofil anlegen". Gehört zu UC11 LegeGastprofilAn.
// Ablauf: Mitarbeiter füllt die Felder aus → speichern() → GastService.
// Die View prüft selbst keine Regeln. Sie liest die Felder aus, fragt den Service
// und zeigt dessen Antwort (Erfolg oder Fehlermeldung) an.
// Die Eingabefelder selbst stehen in GastFormular (gemeinsam mit UC12).
//
// Aufbau (Design "Schlosspark"):
//   Kopf: kleine goldene Überschrift "GÄSTE", Titel, Hinweis zu den Pflichtfeldern
//   Bestätigung nach dem Anlegen (anfangs versteckt)
//   Formular in Abschnitten: Person, Kontakt, Anschrift, Wünsche
//   Aktionsleiste: "Eingaben leeren" links, "Gästeprofil anlegen" rechts
//
// @Route: Die Seite ist im Browser unter /gaeste/neu erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Gäste anlegen.
@Route(value = "gaeste/neu", layout = MitarbeiterLayout.class)
@PageTitle("Gästeprofil anlegen | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class GastAnlegenView extends VerticalLayout {

    // Der Service mit den Regeln aus UC11.
    private final GastService gastService;

    // Die Eingabefelder (UC11 Schritt 1).
    private final GastFormular formular = new GastFormular();

    // Bestätigung nach dem Anlegen. Wird bei jedem Erfolg neu gefüllt.
    private final Card bestaetigung = new Card();

    // Konstruktor: baut die Seite auf. Spring übergibt den GastService automatisch.
    // Bekommt: den GastService. Gibt nichts zurück.
    public GastAnlegenView(GastService gastService) {
        this.gastService = gastService;

        bestaetigung.addClassName("aura-surface-solid");
        bestaetigung.setWidthFull();
        bestaetigung.setVisible(false);

        add(erstelleKopf(), bestaetigung, formular.inAbschnitten(), erstelleAktionsleiste());
    }

    // ---------- Aufbau der Seite ----------

    // Kleine goldene Überschrift, Titel und Hinweis zu den Pflichtfeldern.
    private VerticalLayout erstelleKopf() {
        Span bereich = new Span("Gäste");
        bereich.addClassName("eyebrow");
        H2 titel = new H2("Gästeprofil anlegen");
        Paragraph hinweis = new Paragraph("Felder mit * sind Pflicht. Die Gastnummer vergibt das System automatisch.");
        hinweis.addClassName("nebentext");

        VerticalLayout kopf = new VerticalLayout(bereich, titel, hinweis);
        kopf.setPadding(false);
        kopf.setSpacing(false);
        return kopf;
    }

    // "Eingaben leeren" links, "Gästeprofil anlegen" rechts, wie man es aus anderen Programmen kennt.
    private HorizontalLayout erstelleAktionsleiste() {
        Button leeren = new Button("Eingaben leeren", event -> formular.leeren());
        leeren.addThemeVariants(ButtonVariant.TERTIARY);
        Button anlegen = new Button("Gästeprofil anlegen", VaadinIcon.CHECK.create(), event -> speichern());
        anlegen.addThemeVariants(ButtonVariant.PRIMARY);

        HorizontalLayout leiste = new HorizontalLayout(leeren, anlegen);
        leiste.setWidthFull();
        leiste.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        return leiste;
    }

    // ---------- Ablauf ----------

    // Wird beim Klick auf "Gästeprofil anlegen" aufgerufen (UC11 Schritte 2 bis 4).
    // Bekommt nichts. Gibt nichts zurück.
    private void speichern() {
        GastDaten daten = formular.leseEingaben();

        // Schritt 2: Eingaben prüfen. Bei einem Fehler Meldung zeigen, Eingaben bleiben stehen (E2).
        try {
            gastService.pruefeEingaben(daten);
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }

        // Schritt 3: Gibt es diesen Gast vielleicht schon?
        List<Gast> dubletten = gastService.findeDubletten(daten);

        if (dubletten.isEmpty()) {
            // Keine Dublette → direkt anlegen (Schritt 4).
            anlegen(daten, false);
        } else {
            // E1: Dublette gefunden → Mitarbeiter entscheidet im Dialog.
            // Bei gleicher E-Mail darf er NICHT neu anlegen (E-Mail ist eindeutig).
            boolean neuAnlegenErlaubt = !gastService.emailIstVergeben(daten.email());
            DublettenDialog dialog = new DublettenDialog(
                    dubletten,
                    neuAnlegenErlaubt,
                    gewaehlterGast -> bestehendenGastVerwenden(gewaehlterGast),
                    () -> anlegen(daten, true));
            dialog.open();
        }
    }

    // Legt den Gast über den Service an und zeigt das Ergebnis (UC11 Schritt 4).
    // Bekommt: die Eingaben und ob trotz Dublette angelegt werden soll.
    // Gibt nichts zurück.
    private void anlegen(GastDaten daten, boolean trotzDublette) {
        try {
            Gast neuerGast = gastService.gastprofilAnlegen(daten, trotzDublette);
            zeigeBestaetigung("✓ " + neuerGast.getVollerName() + " angelegt", neuerGast);
            formular.leeren();
        } catch (IllegalArgumentException fehler) {
            // Eingaben bleiben stehen, damit der Mitarbeiter sie korrigieren kann.
            zeigeFehler(fehler.getMessage());
        }
    }

    // Der Mitarbeiter hat im Dublettendialog ein vorhandenes Profil gewählt (UC11 E1).
    // Es wird nichts gespeichert, nur die Gastnummer angezeigt.
    // Später kann die Buchung (Gruppe 3, UC08 E1) hier mit diesem Gast weitermachen.
    // Bekommt: den gewählten Gast. Gibt nichts zurück.
    private void bestehendenGastVerwenden(Gast gast) {
        zeigeBestaetigung("Bestehendes Profil wird verwendet: " + gast.getVollerName(), gast);
        formular.leeren();
    }

    // Füllt die Bestätigungskarte oben und scrollt dorthin.
    // Zwei Wege weiter: noch einen Gast anlegen oder in die Aufenthaltshistorie wechseln.
    // Bekommt: den Titel und den Gast. Gibt nichts zurück.
    private void zeigeBestaetigung(String text, Gast gast) {
        H4 titel = new H4(text);
        titel.getStyle().set("margin", "0");
        Span nummer = new Span("Gastnummer " + gast.getGastNr());
        nummer.addClassName("nebentext");

        Button weiterer = new Button("Weiteren Gast anlegen", event -> bestaetigung.setVisible(false));
        Button historie = new Button("Zur Aufenthaltshistorie", event -> UI.getCurrent().navigate(AufenthaltshistorieView.class));
        historie.addThemeVariants(ButtonVariant.TERTIARY);

        HorizontalLayout knoepfe = new HorizontalLayout(weiterer, historie);
        bestaetigung.removeAll();
        bestaetigung.add(titel, nummer, knoepfe);
        bestaetigung.setVisible(true);
        bestaetigung.scrollIntoView();
    }

    // Rote Meldung in der Mitte, bleibt etwas länger stehen.
    // Bekommt: den Text. Gibt nichts zurück.
    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}
