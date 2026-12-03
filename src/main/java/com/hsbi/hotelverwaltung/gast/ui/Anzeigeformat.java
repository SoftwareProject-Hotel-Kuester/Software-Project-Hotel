package com.hsbi.hotelverwaltung.gast.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Hilfsklasse, damit Datum und Preis auf allen Seiten der Gästeverwaltung gleich aussehen,
// z. B. "04.03.1992" und "360,00 €". Gehört zu UC12 und UC13.
//
// Die Methoden sind static: Man ruft sie direkt auf, z. B. Anzeigeformat.datum(...),
// ohne vorher ein Objekt zu erzeugen.
// final + privater Konstruktor: Von dieser Klasse soll niemand ein Objekt erzeugen.
final class Anzeigeformat {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private Anzeigeformat() {
    }

    // Bekommt: ein Datum. Gibt zurück: z. B. "04.03.1992", oder "–", wenn kein Datum da ist.
    static String datum(LocalDate datum) {
        if (datum == null) {
            return "–";
        }
        return datum.format(DATUM);
    }

    // Bekommt: einen Betrag. Gibt zurück: z. B. "360,00 €", oder "–", wenn kein Betrag da ist.
    static String preis(BigDecimal betrag) {
        if (betrag == null) {
            return "–";
        }
        return NumberFormat.getCurrencyInstance(Locale.GERMANY).format(betrag);
    }
}
