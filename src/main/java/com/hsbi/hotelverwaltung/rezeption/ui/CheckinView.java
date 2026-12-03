package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.buchung.ui.BuchungErfassenView;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckinService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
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
import java.util.Locale;

// Seite "Check-in". Gehört zu UC22 FühreCheckInDurch.
// Die Anreisen sind nach Anreisetag gegliedert, jede Buchung ist eine Karte:
//   - "Heute" und "Verspätet": Karte anklicken → CheckinDialog (Schritte 3 bis 5, E1)
//   - "Demnächst" (morgen, übermorgen): nur zur Info, grau, noch kein Check-in möglich
// Oben rechts: "Neue Buchung erfassen" für Gäste ohne Buchung (E2 → UC08).
// Die View prüft selbst keine Regeln, sie fragt den CheckinService.
//
// @Route: Die Seite ist unter /rezeption/checkin erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen einchecken.
@Route(value = "rezeption/checkin", layout = MitarbeiterLayout.class)
@PageTitle("Check-in | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckinView extends VerticalLayout {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Für die Überschriften der Tage, z. B. "Donnerstag, 03.12.2026".
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN);

    // Wie viele Tage voraus die Vorschau "Demnächst" zeigt.
    private static final int VORSCHAU_TAGE = 2;

    private final CheckinService checkinService;

    // Hier stehen die Tagesabschnitte mit den Karten. Wird bei jedem Laden neu gefüllt.
    private final VerticalLayout tage = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckinService automatisch.
    public CheckinView(CheckinService checkinService) {
        this.checkinService = checkinService;

        tage.setPadding(false);
        add(erstelleKopfzeile(), erstelleAnleitung(), tage);
        listeLaden();
    }

    // Überschrift links, Knöpfe rechts.
    // E2: "Neue Buchung erfassen" führt zur Buchungsmaske von UC08 (Fynn).
    private HorizontalLayout erstelleKopfzeile() {
        Button neueBuchung = new Button("Neue Buchung erfassen", VaadinIcon.PLUS.create(),
                event -> UI.getCurrent().navigate(BuchungErfassenView.class));
        neueBuchung.addThemeVariants(ButtonVariant.PRIMARY);
        neueBuchung.setTooltipText("Für Gäste ohne Buchung, z. B. spontan an der Rezeption");

        Button aktualisieren = new Button(VaadinIcon.REFRESH.create(), event -> listeLaden());
        aktualisieren.addThemeVariants(ButtonVariant.TERTIARY);
        aktualisieren.setTooltipText("Liste aktualisieren");

        HorizontalLayout knoepfe = new HorizontalLayout(aktualisieren, neueBuchung);
        knoepfe.setAlignItems(FlexComponent.Alignment.CENTER);

        HorizontalLayout kopf = new HorizontalLayout(new H2("Check-in"), knoepfe);
        kopf.setWidthFull();
        kopf.setAlignItems(FlexComponent.Alignment.CENTER);
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        return kopf;
    }

    // Kurze Anleitung unter der Überschrift: wann anklicken, wann "Neue Buchung erfassen" (E2).
    private VerticalLayout erstelleAnleitung() {
        Paragraph einchecken = new Paragraph("Eine Buchung anklicken, um den Gast einzuchecken.");
        Paragraph ohneBuchung = new Paragraph("Gast hat keine Buchung, z. B. weil er spontan an der Rezeption steht? "
                + "Dann zuerst über „Neue Buchung erfassen“ eine Buchung ab heute anlegen. "
                + "Danach erscheint der Gast hier unter „Heute“ und kann eingecheckt werden.");
        ohneBuchung.getStyle().set("color", "#5f6b7a").set("font-size", "0.9em");
        einchecken.getStyle().set("margin", "0");
        ohneBuchung.getStyle().set("margin", "0");

        VerticalLayout anleitung = new VerticalLayout(einchecken, ohneBuchung);
        anleitung.setPadding(false);
        anleitung.setSpacing(false);
        return anleitung;
    }

    // Lädt Anreisen und Vorschau neu und baut die Tagesabschnitte auf.
    private void listeLaden() {
        tage.removeAll();
        LocalDate heute = LocalDate.now();

        // 1. Heute und verspätet: kann eingecheckt werden. Die Liste ist nach Anreise sortiert.
        List<Buchung> anreisen = checkinService.ladeAnreisen(heute);
        if (anreisen.isEmpty()) {
            tage.add(new H3(tagesUeberschrift(heute, heute)), hinweis("Heute reist niemand mehr an."));
        }
        tageAnzeigen(anreisen, heute, true);

        // 2. Demnächst: nur zur Info.
        tageAnzeigen(checkinService.ladeKommendeAnreisen(heute, VORSCHAU_TAGE), heute, false);
    }

    // Gliedert eine nach Anreise sortierte Liste in Abschnitte: Jedes Mal, wenn sich das
    // Anreisedatum ändert, beginnt ein neuer Abschnitt mit Überschrift.
    // Bekommt: die Buchungen, heute und ob die Karten anklickbar sind (Check-in möglich).
    private void tageAnzeigen(List<Buchung> buchungen, LocalDate heute, boolean eincheckbar) {
        LocalDate aktuellerTag = null;
        Div karten = null;
        for (Buchung buchung : buchungen) {
            if (!buchung.getAnreise().equals(aktuellerTag)) {
                // Neuer Tag → Überschrift und neuer Bereich für die Karten.
                aktuellerTag = buchung.getAnreise();
                karten = new Div();
                karten.getStyle()
                        .set("display", "flex")
                        .set("flex-direction", "column")
                        .set("gap", "0.5rem")
                        .set("width", "100%");
                tage.add(new H3(tagesUeberschrift(aktuellerTag, heute)), karten);
            }
            karten.add(karte(buchung, eincheckbar));
        }
    }

    // Überschrift eines Tages, z. B. "Heute · Donnerstag, 03.12.2026" oder "Verspätet · Mittwoch, 02.12.2026".
    private String tagesUeberschrift(LocalDate tag, LocalDate heute) {
        String datum = tag.format(TAG);
        if (tag.equals(heute)) {
            return "Heute · " + datum;
        }
        if (tag.isBefore(heute)) {
            return "Verspätet · " + datum;
        }
        if (tag.equals(heute.plusDays(1))) {
            return "Morgen · " + datum;
        }
        return "Demnächst · " + datum;
    }

    // Eine Karte für eine Buchung: links Gast und Buchung, in der Mitte das Zimmer, rechts der Status.
    // Anklickbare Karten öffnen den Check-in-Dialog, die anderen sind grau.
    private Div karte(Buchung buchung, boolean eincheckbar) {
        // Links: Name groß, darunter Buchungsnummer, Zeitraum und Nächte klein.
        Span name = new Span(buchung.getGast().getVollerName());
        name.getStyle().set("font-weight", "600").set("font-size", "1.05em");
        Span details = new Span("Buchung " + buchung.getBuchungsNr() + " · "
                + buchung.getAnreise().format(DATUM) + " bis " + buchung.getAbreise().format(DATUM)
                + " · " + buchung.anzahlNaechte() + " Nächte");
        details.getStyle().set("color", "#5f6b7a").set("font-size", "0.9em");
        VerticalLayout links = new VerticalLayout(name, details);
        links.setPadding(false);
        links.setSpacing(false);

        // Mitte: Zimmer.
        Span zimmer = new Span("Zimmer " + buchung.getZimmer().getKurzbeschreibung());

        // Rechts: Status.
        Span status = eincheckbar
                ? zimmerKennzeichen(buchung.getZimmer())
                : kennzeichen("Check-in ab Anreisetag", "#5f6b7a", "#eef1f5");

        HorizontalLayout zeile = new HorizontalLayout(links, zimmer, status);
        zeile.setWidthFull();
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        zeile.setFlexGrow(1, links);

        Div karte = new Div(zeile);
        karte.getStyle()
                .set("border", "1px solid #d5dbe3")
                .set("border-radius", "10px")
                .set("padding", "0.75rem 1rem")
                .set("background-color", "white");
        if (eincheckbar) {
            // Linker grüner/oranger Rand zeigt auf einen Blick, ob das Zimmer bereit ist.
            String farbe = checkinService.istBezugsfertig(buchung.getZimmer()) ? "#1b7a3a" : "#a35200";
            karte.getStyle().set("border-left", "5px solid " + farbe).set("cursor", "pointer");
            karte.addClickListener(event -> dialogOeffnen(buchung));
        } else {
            karte.getStyle().set("opacity", "0.6");
        }
        return karte;
    }

    // Schritt 3: Bestätigungsdialog für die angeklickte Buchung.
    // Die Buchung wird neu geladen, damit Gast- und Zimmerdaten aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkinService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            listeLaden();
            return;
        }
        boolean bezugsfertig = checkinService.istBezugsfertig(buchung.getZimmer());
        String grund = checkinService.grundNichtBezugsfertig(buchung.getZimmer());
        new CheckinDialog(buchung, bezugsfertig, grund,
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
            zeigeErfolg(eingecheckt.getGast().getVollerName() + " ist eingecheckt. Zimmer "
                    + eingecheckt.getZimmer().getZimmerNr());
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // Nichts wurde gespeichert (Transaktion). Meldung zeigen.
            zeigeFehler(fehler.getMessage());
        }
        listeLaden();
    }

    // Kennzeichen "bereit" (grün) oder der Grund, warum nicht (orange).
    private Span zimmerKennzeichen(Zimmer zimmer) {
        if (checkinService.istBezugsfertig(zimmer)) {
            return kennzeichen("bereit", "#1b7a3a", "#e3f6e9");
        }
        return kennzeichen(checkinService.grundNichtBezugsfertig(zimmer), "#a35200", "#fff1e0");
    }

    // Farbiges, abgerundetes Kennzeichen.
    private Span kennzeichen(String text, String farbe, String hintergrund) {
        Span span = new Span(text);
        span.getStyle().set("color", farbe).set("background-color", hintergrund)
                .set("border-radius", "999px").set("padding", "0.15em 0.7em")
                .set("white-space", "nowrap").set("font-size", "0.9em");
        return span;
    }

    // Grauer Hinweistext, z. B. wenn heute niemand anreist.
    private Paragraph hinweis(String text) {
        Paragraph absatz = new Paragraph(text);
        absatz.getStyle().set("color", "#5f6b7a");
        return absatz;
    }

    private void zeigeErfolg(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.BOTTOM_START);
        meldung.addThemeVariants(NotificationVariant.SUCCESS);
    }

    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}
