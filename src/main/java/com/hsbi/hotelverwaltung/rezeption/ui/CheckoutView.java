package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckoutService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Seite "Check-out". Gehört zu UC23 FühreCheckOutDurch.
// Aufgebaut wie die Check-in-Seite: Die eingecheckten Gäste sind nach Abreisetag gegliedert,
// jeder Gast ist eine Karte. Karte anklicken → CheckoutDialog mit der Aufenthaltsübersicht (Schritt 4).
//   - "Überfällig": Abreise war schon (rot)
//   - "Heute":      reguläre Abreise (grün)
//   - "Morgen" / "Später": Gast ist noch länger gebucht → Check-out nur als vorzeitige Abreise (E1, blau)
// Die View prüft selbst keine Regeln, sie fragt den CheckoutService.
//
// @Route: Die Seite ist unter /rezeption/checkout erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen auschecken.
@Route(value = "rezeption/checkout", layout = MitarbeiterLayout.class)
@PageTitle("Check-out | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckoutView extends VerticalLayout {

    // Für die Überschriften der Tage, z. B. "Montag, 07.12.2026".
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN);

    // Farben der Karten und Kennzeichen (gleiche Töne wie auf der Check-in-Seite).
    private static final String GRUEN = "#1b7a3a";
    private static final String ROT = "#b3261e";
    private static final String BLAU = "#2f5b8a";

    private final CheckoutService checkoutService;

    // Hier stehen die Tagesabschnitte mit den Karten. Wird bei jedem Laden neu gefüllt.
    private final VerticalLayout tage = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckoutService automatisch.
    public CheckoutView(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;

        tage.setPadding(false);
        add(erstelleKopfzeile(), erstelleAnleitung(), tage);
        listeLaden();
    }

    // Überschrift links, Aktualisieren rechts.
    private HorizontalLayout erstelleKopfzeile() {
        Button aktualisieren = new Button(VaadinIcon.REFRESH.create(), event -> listeLaden());
        aktualisieren.addThemeVariants(ButtonVariant.TERTIARY);
        aktualisieren.setTooltipText("Liste aktualisieren");

        HorizontalLayout kopf = new HorizontalLayout(new H2("Check-out"), aktualisieren);
        kopf.setWidthFull();
        kopf.setAlignItems(FlexComponent.Alignment.CENTER);
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        return kopf;
    }

    // Kurze Anleitung: wann anklicken, was bei einer früheren Abreise passiert (E1).
    private VerticalLayout erstelleAnleitung() {
        Paragraph auschecken = new Paragraph("Einen Gast anklicken, um ihn auszuchecken.");
        Paragraph frueher = new Paragraph("Reist ein Gast früher ab als gebucht, steht er unter „Morgen“ oder „Später“. "
                + "Beim Check-out wird sein Aufenthalt dann auf heute verkürzt und der Preis neu berechnet.");
        frueher.getStyle().set("color", "#5f6b7a").set("font-size", "0.9em");
        auschecken.getStyle().set("margin", "0");
        frueher.getStyle().set("margin", "0");

        VerticalLayout anleitung = new VerticalLayout(auschecken, frueher);
        anleitung.setPadding(false);
        anleitung.setSpacing(false);
        return anleitung;
    }

    // Lädt alle eingecheckten Gäste neu und baut die Tagesabschnitte auf (Schritt 2).
    // Reihenfolge: überfällig, heute, später. Die Liste vom Service ist schon nach Abreise sortiert.
    private void listeLaden() {
        tage.removeAll();
        LocalDate heute = LocalDate.now();

        List<Buchung> eingecheckt = checkoutService.ladeEingecheckte();
        if (eingecheckt.isEmpty()) {
            tage.add(hinweis("Zurzeit ist kein Gast eingecheckt."));
            return;
        }

        // In drei Gruppen aufteilen.
        List<Buchung> ueberfaellig = new ArrayList<>();
        List<Buchung> abreiseHeute = new ArrayList<>();
        List<Buchung> spaeter = new ArrayList<>();
        for (Buchung buchung : eingecheckt) {
            if (checkoutService.istUeberfaellig(buchung, heute)) {
                ueberfaellig.add(buchung);
            } else if (checkoutService.reistFrueherAb(buchung, heute)) {
                spaeter.add(buchung);
            } else {
                abreiseHeute.add(buchung);
            }
        }

        tageAnzeigen(ueberfaellig, heute);
        if (abreiseHeute.isEmpty()) {
            tage.add(new H3(tagesUeberschrift(heute, heute)), hinweis("Heute reist planmäßig niemand ab."));
        }
        tageAnzeigen(abreiseHeute, heute);
        tageAnzeigen(spaeter, heute);
    }

    // Gliedert die nach Abreise sortierte Liste in Abschnitte: Jedes Mal, wenn sich das
    // Abreisedatum ändert, beginnt ein neuer Abschnitt mit Überschrift.
    private void tageAnzeigen(List<Buchung> buchungen, LocalDate heute) {
        LocalDate aktuellerTag = null;
        Div karten = null;
        for (Buchung buchung : buchungen) {
            if (!buchung.getAbreise().equals(aktuellerTag)) {
                aktuellerTag = buchung.getAbreise();
                karten = new Div();
                karten.getStyle()
                        .set("display", "flex")
                        .set("flex-direction", "column")
                        .set("gap", "0.5rem")
                        .set("width", "100%");
                tage.add(new H3(tagesUeberschrift(aktuellerTag, heute)), karten);
            }
            karten.add(karte(buchung, heute));
        }
    }

    // Überschrift eines Abreisetages, z. B. "Heute · Montag, 07.12.2026" oder "Überfällig · Sonntag, 06.12.2026".
    private String tagesUeberschrift(LocalDate tag, LocalDate heute) {
        String datum = tag.format(TAG);
        if (tag.equals(heute)) {
            return "Heute · " + datum;
        }
        if (tag.isBefore(heute)) {
            return "Überfällig · " + datum;
        }
        if (tag.equals(heute.plusDays(1))) {
            return "Morgen · " + datum;
        }
        return "Später · " + datum;
    }

    // Eine Karte für einen eingecheckten Gast: links Gast und Aufenthalt, in der Mitte das Zimmer,
    // rechts ein Kennzeichen. Der farbige Rand zeigt, ob regulär, überfällig oder vorzeitig.
    private Div karte(Buchung buchung, LocalDate heute) {
        Span name = new Span(buchung.getGast().getVollerName());
        name.getStyle().set("font-weight", "600").set("font-size", "1.05em");
        Span details = new Span("Buchung " + buchung.getBuchungsNr() + " · "
                + buchung.getAnreise().format(CheckinView.DATUM) + " bis " + buchung.getAbreise().format(CheckinView.DATUM)
                + " · " + buchung.anzahlNaechte() + " Nächte · " + CheckoutDialog.preis(buchung.getGesamtpreis()));
        details.getStyle().set("color", "#5f6b7a").set("font-size", "0.9em");
        VerticalLayout links = new VerticalLayout(name, details);
        links.setPadding(false);
        links.setSpacing(false);

        Span zimmer = new Span("Zimmer " + buchung.getZimmer().getKurzbeschreibung());

        // Kennzeichen und Farbe je nach Abreise.
        String farbe;
        Span kennzeichen;
        if (checkoutService.istUeberfaellig(buchung, heute)) {
            long tageZuSpaet = ChronoUnit.DAYS.between(buchung.getAbreise(), heute);
            farbe = ROT;
            kennzeichen = kennzeichen("überfällig seit " + tageZuSpaet + (tageZuSpaet == 1 ? " Tag" : " Tagen"),
                    ROT, "#fde7e5");
        } else if (checkoutService.reistFrueherAb(buchung, heute)) {
            farbe = BLAU;
            kennzeichen = kennzeichen("vorzeitige Abreise", BLAU, "#e6eef7");
        } else {
            farbe = GRUEN;
            kennzeichen = kennzeichen("Abreise heute", GRUEN, "#e3f6e9");
        }

        HorizontalLayout zeile = new HorizontalLayout(links, zimmer, kennzeichen);
        zeile.setWidthFull();
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        zeile.setFlexGrow(1, links);

        Div karte = new Div(zeile);
        karte.getStyle()
                .set("border", "1px solid #d5dbe3")
                .set("border-left", "5px solid " + farbe)
                .set("border-radius", "10px")
                .set("padding", "0.75rem 1rem")
                .set("background-color", "white")
                .set("cursor", "pointer");
        karte.addClickListener(event -> dialogOeffnen(buchung));
        return karte;
    }

    // Schritt 3 und 4: Aufenthaltsübersicht für die angeklickte Buchung.
    // Die Buchung wird neu geladen, damit Zeitraum und Preis aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkoutService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            listeLaden();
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
                BigDecimal preis = ausgecheckt.getGesamtpreis();
                text += " Neuer Gesamtpreis: " + CheckoutDialog.preis(preis) + ".";
            }
            zeigeErfolg(text);
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // Nichts wurde gespeichert (Transaktion). Meldung zeigen.
            zeigeFehler(fehler.getMessage());
        }
        listeLaden();
    }

    // Farbiges, abgerundetes Kennzeichen.
    private Span kennzeichen(String text, String farbe, String hintergrund) {
        Span span = new Span(text);
        span.getStyle().set("color", farbe).set("background-color", hintergrund)
                .set("border-radius", "999px").set("padding", "0.15em 0.7em")
                .set("white-space", "nowrap").set("font-size", "0.9em");
        return span;
    }

    // Grauer Hinweistext, z. B. wenn niemand eingecheckt ist.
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
