package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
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
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

// Seite "Kosten" der Hotelleitung. Gehört zu UC33 ErfasseKosten.
// Oben: Zeitraum wählen, "Kosten berechnen" (nur ansehen) oder "Kosten speichern" (für die Statistik).
// Unten: Kosten je Zimmerklasse plus Gesamtkosten.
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

    // Tabelle mit den Kostenposten des zuletzt erfassten Zeitraums.
    private final Grid<Kostenposten> tabelle = new Grid<>();

    // Feld unten in der Tabelle, in dem die Gesamtkosten stehen.
    private final Span gesamtkosten = new Span();

    // Text über der Tabelle: sagt, ob die Zahlen nur berechnet oder schon gespeichert sind.
    private final Paragraph anzeigeHinweis = new Paragraph();

    // Baut die Seite auf (UC33, Schritt 1: Hotelleitung ruft "Kosten erfassen" auf).
    // Bekommt: den KostenService (Spring übergibt ihn automatisch).
    public KostenView(KostenService kostenService) {
        this.kostenService = kostenService;

        // Schritt 1: Datumsfelder auf deutsches Format stellen (z. B. 01.11.2026).
        von.setLocale(Locale.GERMANY);
        bis.setLocale(Locale.GERMANY);

        // Schritt 2: Zwei Buttons.
        // "Kosten berechnen" zeigt nur an (beliebig oft). "Kosten speichern" legt sie für die Statistik ab.
        Button berechnen = new Button("Kosten berechnen", klick -> kostenBerechnen());
        berechnen.addThemeVariants(ButtonVariant.PRIMARY);
        Button speichern = new Button("Kosten speichern", klick -> kostenSpeichern());

        // Schritt 3: Felder und Buttons nebeneinander, unten bündig ausgerichtet.
        HorizontalLayout eingabe = new HorizontalLayout(von, bis, berechnen, speichern);
        eingabe.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.BASELINE);

        // Schritt 4: Tabelle vorbereiten. Beim Öffnen steht dort der zuletzt gespeicherte Zeitraum.
        erstelleTabelle();
        zeigeKosten(kostenService.kostenpostenDesLetztenZeitraums(), "Zuletzt gespeicherter Zeitraum:");

        add(new H2("Kosten"),
                new Paragraph("Zeitraum wählen und berechnen. Gespeicherte Kosten nutzt die Statistik. "
                        + "Jeder Zeitraum kann nur einmal gespeichert werden."),
                eingabe, anzeigeHinweis, tabelle);
    }

    // Legt die Spalten der Tabelle fest und darunter die Zeile "Gesamtkosten".
    private void erstelleTabelle() {
        tabelle.addColumn(posten -> posten.getZeitraumVon().format(DATUMSFORMAT)).setHeader("Von");
        tabelle.addColumn(posten -> posten.getZeitraumBis().format(DATUMSFORMAT)).setHeader("Bis");
        Grid.Column<Kostenposten> klasseSpalte =
                tabelle.addColumn(posten -> posten.getZimmerklasse().getBezeichnung()).setHeader("Zimmerklasse");
        Grid.Column<Kostenposten> betragSpalte =
                tabelle.addColumn(posten -> GELDFORMAT.format(posten.getBetrag())).setHeader("Betrag");

        // Footer = Fußzeile unter allen Zeilen, durch eine Linie abgetrennt (wie der Strich auf einer Rechnung).
        // Links steht "Gesamtkosten", rechts darunter die Summe aller Beträge.
        Span gesamtText = new Span("Gesamtkosten");
        gesamtText.getStyle().set("font-weight", "bold");
        gesamtkosten.getStyle().set("font-weight", "bold");
        klasseSpalte.setFooter(gesamtText);
        betragSpalte.setFooter(gesamtkosten);

        // Alle Zeilen zeigen, ohne eigenen Scrollbalken in der Tabelle.
        tabelle.setAllRowsVisible(true);
    }

    // Klick auf "Kosten berechnen" (UC33, Schritte 2 und 3): nur anzeigen, nichts speichern.
    private void kostenBerechnen() {
        try {
            List<Kostenposten> posten = kostenService.kostenBerechnen(von.getValue(), bis.getValue());
            zeigeKosten(posten, "Berechnet, noch nicht gespeichert:");
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
        }
    }

    // Klick auf "Kosten speichern" (UC33, Schritte 4 und 5): berechnen und für die Statistik speichern.
    private void kostenSpeichern() {
        try {
            List<Kostenposten> posten = kostenService.kostenSpeichern(von.getValue(), bis.getValue());
            zeigeKosten(posten, "Gespeichert:");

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

    // Zeigt Kostenposten in der Tabelle, rechnet die Gesamtkosten neu und setzt den Hinweis darüber.
    // Bekommt: die Posten und den Hinweistext (z. B. "Gespeichert:").
    private void zeigeKosten(List<Kostenposten> posten, String hinweis) {
        tabelle.setItems(posten);
        gesamtkosten.setText(GELDFORMAT.format(summe(posten)));
        anzeigeHinweis.setText(hinweis);
    }
}
