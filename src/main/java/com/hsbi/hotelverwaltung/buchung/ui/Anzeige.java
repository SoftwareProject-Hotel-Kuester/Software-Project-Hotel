// Fynn
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Hilfsklasse für die Buchungsseiten (UC08 bis UC10): Datum, Preise und Meldungen
// sollen auf allen drei Seiten gleich aussehen.
// Die Methoden sind static: Man ruft sie direkt auf, z. B. Anzeige.preis(...).
final class Anzeige {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Kein Objekt nötig, deshalb privater Konstruktor.
    private Anzeige() {
    }

    // Bekommt: ein Datum. Gibt zurück: z. B. "15.06.2026" (leer bei null).
    static String datum(LocalDate datum) {
        return datum == null ? "" : DATUM.format(datum);
    }

    // Bekommt: einen Betrag. Gibt zurück: z. B. "320,00 €" (leer bei null).
    static String preis(BigDecimal betrag) {
        return betrag == null ? "" : NumberFormat.getCurrencyInstance(Locale.GERMANY).format(betrag);
    }

    // Bekommt: Anreise und Abreise. Gibt zurück: z. B. "15.06.2026 bis 18.06.2026".
    static String zeitraum(LocalDate anreise, LocalDate abreise) {
        return datum(anreise) + " bis " + datum(abreise);
    }

    // Bekommt: ein Zimmer. Gibt zurück: z. B. "Zimmer 304 (Doppelzimmer, Standard)".
    static String zimmer(Zimmer zimmer) {
        return "Zimmer " + zimmer.getZimmerNr() + " (" + zimmer.getBelegungsart().getBezeichnung()
                + ", " + zimmer.getZimmerklasse().getBezeichnung() + ")";
    }

    // Die wichtigsten Daten einer Buchung untereinander, z. B. für Dialoge und Bestätigungen.
    // Bekommt: die Buchung. Gibt zurück: einen Block mit Absätzen.
    static VerticalLayout buchungsdetails(Buchung buchung) {
        VerticalLayout details = new VerticalLayout(
                new Paragraph("Gast: " + buchung.getGast().getVollerName()),
                new Paragraph(zimmer(buchung.getZimmer())),
                new Paragraph("Zeitraum: " + zeitraum(buchung.getAnreise(), buchung.getAbreise())
                        + " (" + buchung.anzahlNaechte() + " Nächte)"),
                new Paragraph("Gesamtpreis: " + preis(buchung.getGesamtpreis())),
                new Paragraph("Status: " + buchung.getStatus().getBezeichnung()));
        details.setPadding(false);
        details.setSpacing(false);
        return details;
    }

    // Grüne Meldung unten links, wie auf den Gast-Seiten.
    static void erfolg(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.BOTTOM_START);
        meldung.addThemeVariants(NotificationVariant.SUCCESS);
    }

    // Rote Meldung in der Mitte, bleibt etwas länger stehen.
    static void fehler(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }

    // Neutrale Meldung, z. B. nach "Abbrechen".
    static void hinweis(String text) {
        Notification.show(text, 3000, Notification.Position.BOTTOM_START);
    }
}