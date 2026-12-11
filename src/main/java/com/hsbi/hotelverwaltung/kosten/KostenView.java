package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

// Seite "Kosten" der Hotelleitung. Gehört zu UC33 ErfasseKosten.
// Oben: Karte "Zeitraum" mit Von, Bis, "Letzter Monat" und "Berechnen".
// Darunter: Karte mit den Gesamtkosten, einem Status (berechnet oder gespeichert),
// den Kosten je Zimmerklasse und dem Button "Kosten speichern" (für die Statistik).
//
// @Route: erreichbar unter http://localhost:8080/verwaltung/kosten, im Rahmen mit Menü.
// @RolesAllowed("HOTELLEITUNG"): Nur die Hotelleitung darf Kosten erfassen (primärer Nutzer in UC33).
@Route(value = "verwaltung/kosten", layout = MitarbeiterLayout.class)
@PageTitle("Kosten | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class KostenView extends VerticalLayout {

    // Datum wie "01.11.2026" und Geld wie "9.350,00 €".
    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final NumberFormat GELDFORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final KostenService kostenService;

    // Eingabefelder für den Zeitraum (UC33, Schritt 2).
    private final DatePicker von = new DatePicker("Von (erste Nacht)");
    private final DatePicker bis = new DatePicker("Bis (letzte Nacht)");

    // Karte mit dem Ergebnis. Card ist ein heller Kasten mit Kopf, Inhalt und Fußzeile.
    private final Card ergebnis = new Card();
    // Große Zahl oben in der Karte, z. B. "9.375,00 €".
    private final Span gesamtkosten = new Span();
    // Zeitraum unter der Zahl, z. B. "Gesamtkosten 01.11.2026 – 30.11.2026 · 30 Nächte".
    private final Span zeitraum = new Span();
    // Badge: zeigt, ob die Zahlen nur berechnet oder schon gespeichert sind.
    private final Badge status = new Badge();
    // Tabelle mit einer Zeile pro Zimmerklasse.
    private final Grid<Kostenposten> tabelle = new Grid<>();
    // Speichern geht erst, wenn etwas berechnet und noch nicht gespeichert ist.
    private final Button speichern = new Button("Kosten speichern", klick -> kostenSpeichern());

    // Baut die Seite auf (UC33, Schritt 1: Hotelleitung ruft "Kosten erfassen" auf).
    // Bekommt: den KostenService (Spring übergibt ihn automatisch).
    public KostenView(KostenService kostenService) {
        this.kostenService = kostenService;
        setMaxWidth("860px");

        // Schritt 1: Karte "Zeitraum". Datumsfelder im deutschen Format (z. B. 01.11.2026).
        von.setLocale(Locale.GERMANY);
        bis.setLocale(Locale.GERMANY);
        Button letzterMonat = new Button("Letzter Monat", klick -> letztenMonatBerechnen());
        letzterMonat.addThemeVariants(ButtonVariant.TERTIARY);
        Button berechnen = new Button("Berechnen", klick -> kostenBerechnen());
        berechnen.addThemeVariants(ButtonVariant.PRIMARY);
        HorizontalLayout eingabe = new HorizontalLayout(von, bis, letzterMonat, berechnen);
        eingabe.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.BASELINE);
        eingabe.setWrap(true);
        Card zeitraumKarte = new Card();
        zeitraumKarte.add(eingabe);
        zeitraumKarte.setWidthFull();

        // Schritt 2: Karte "Ergebnis". Die Zahl ist der Titel, der Zeitraum steht darunter, der Status rechts.
        gesamtkosten.addClassName("gesamtkosten");
        zeitraum.addClassName("nebentext");
        ergebnis.setTitle(gesamtkosten);
        ergebnis.setSubtitle(zeitraum);
        ergebnis.setHeaderSuffix(status);
        ergebnis.add(tabelle);
        speichern.addThemeVariants(ButtonVariant.PRIMARY);
        Span speicherHinweis = new Span("Jeder Zeitraum kann nur einmal gespeichert werden.");
        speicherHinweis.addClassName("nebentext");
        ergebnis.addToFooter(speicherHinweis, speichern);
        ergebnis.setWidthFull();

        // Schritt 3: Tabelle vorbereiten. Beim Öffnen steht dort der zuletzt gespeicherte Zeitraum.
        erstelleTabelle();
        zeigeKosten(kostenService.kostenpostenDesLetztenZeitraums(), true);

        Paragraph erklaerung = new Paragraph("Kosten je Zimmerklasse für einen Zeitraum. "
                + "Gespeicherte Zeiträume nutzt die Statistik.");
        erklaerung.addClassName("nebentext");
        add(new H2("Kosten"), erklaerung, zeitraumKarte, ergebnis);
    }

    // Legt die zwei Spalten der Tabelle fest. Der Zeitraum steht oben in der Karte, nicht in jeder Zeile.
    private void erstelleTabelle() {
        tabelle.addColumn(posten -> posten.getZimmerklasse().getBezeichnung()).setHeader("Zimmerklasse");
        // Beträge rechtsbündig, damit Komma unter Komma steht (wie auf einer Rechnung).
        tabelle.addColumn(posten -> GELDFORMAT.format(posten.getBetrag())).setHeader("Betrag")
                .setTextAlign(ColumnTextAlign.END);
        // Alle Zeilen zeigen, ohne eigenen Scrollbalken in der Tabelle.
        tabelle.setAllRowsVisible(true);
    }

    // Klick auf "Letzter Monat": trägt den ganzen Vormonat ein und berechnet sofort.
    // Beispiel heute 11.12.2026: Von 01.11.2026, Bis 30.11.2026.
    private void letztenMonatBerechnen() {
        LocalDate ersterTagDiesesMonats = LocalDate.now().withDayOfMonth(1);
        von.setValue(ersterTagDiesesMonats.minusMonths(1));
        bis.setValue(ersterTagDiesesMonats.minusDays(1));
        kostenBerechnen();
    }

    // Klick auf "Berechnen" (UC33, Schritte 2 und 3): nur anzeigen, nichts speichern.
    private void kostenBerechnen() {
        try {
            zeigeKosten(kostenService.kostenBerechnen(von.getValue(), bis.getValue()), false);
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
        }
    }

    // Klick auf "Kosten speichern" (UC33, Schritte 4 und 5): berechnen und für die Statistik speichern.
    private void kostenSpeichern() {
        try {
            List<Kostenposten> posten = kostenService.kostenSpeichern(von.getValue(), bis.getValue());
            zeigeKosten(posten, true);

            // Erfolg melden (UC33, Schritt 5).
            Notification meldung = Notification.show("Kosten gespeichert: " + GELDFORMAT.format(summe(posten)));
            meldung.addThemeVariants(NotificationVariant.SUCCESS);
        } catch (IllegalArgumentException fehler) {
            // Z. B. Zeitraum schon gespeichert (E1). Der Text kommt aus dem Service.
            zeigeFehler(fehler.getMessage());
        }
    }

    // Zeigt eine rote Fehlermeldung in der Mitte, 5 Sekunden lang.
    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 5000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }

    // Addiert die Beträge mehrerer Kostenposten, für die Erfolgsmeldung und die Gesamtkosten.
    // Bekommt: die Kostenposten. Gibt zurück: die Summe aller Beträge.
    private BigDecimal summe(List<Kostenposten> posten) {
        BigDecimal summe = BigDecimal.ZERO;
        for (Kostenposten einPosten : posten) {
            summe = summe.add(einPosten.getBetrag());
        }
        return summe;
    }

    // Füllt die Ergebnis-Karte: Gesamtkosten, Zeitraum, Status und Tabelle.
    // Bekommt: die Posten und ob sie schon gespeichert sind.
    private void zeigeKosten(List<Kostenposten> posten, boolean gespeichert) {
        // Ohne Posten (noch nie etwas gespeichert) bleibt die Karte unsichtbar.
        ergebnis.setVisible(!posten.isEmpty());
        if (posten.isEmpty()) {
            return;
        }

        // Alle Posten haben denselben Zeitraum, deshalb reicht der erste.
        LocalDate erste = posten.get(0).getZeitraumVon();
        LocalDate letzte = posten.get(0).getZeitraumBis();
        long naechte = ChronoUnit.DAYS.between(erste, letzte) + 1;
        String naechteText = naechte + " Nächte";
        if (naechte == 1) {
            naechteText = "1 Nacht";
        }
        zeitraum.setText("Gesamtkosten " + erste.format(DATUMSFORMAT) + " – " + letzte.format(DATUMSFORMAT)
                + " · " + naechteText);
        gesamtkosten.setText(GELDFORMAT.format(summe(posten)));
        tabelle.setItems(posten);

        // Status: grün "Gespeichert" oder orange "Noch nicht gespeichert".
        // Gespeicherte Zahlen kann man nicht noch einmal speichern, deshalb ist der Button dann aus.
        status.removeThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.WARNING);
        if (gespeichert) {
            status.setText("Gespeichert");
            status.addThemeVariants(BadgeVariant.SUCCESS);
        } else {
            status.setText("Noch nicht gespeichert");
            status.addThemeVariants(BadgeVariant.WARNING);
        }
        speichern.setEnabled(!gespeichert);
    }
}
