// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

// Autor: DogaHSBI (Lukas Pohlmann)
// Das fertige Ergebnis einer Auswertung (UC31). Es ist eine Tabelle: Spalten, eine Zeile pro
// Tag oder Monat und eine Gesamtzeile. Anzeige, Diagramm und Export (UC32) lesen alle von hier,
// deshalb zeigen sie immer dieselben Zahlen.
//
// "von" ist die erste Nacht, "bis" die letzte Nacht des Zeitraums (wie bei den Kosten, UC33).
// "zimmerklasse" ist der Filter, null bedeutet alle Klassen.
// "hinweise" erklären, was man beim Lesen der Zahlen wissen muss.
public record Statistik(Statistikart art, LocalDate von, LocalDate bis, Zimmerklasse zimmerklasse,
                        List<Spalte> spalten, List<Zeile> zeilen, Zeile gesamt,
                        boolean hatDaten, List<String> hinweise) {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // In welcher Einheit die Zahlen einer Spalte stehen.
    public enum Einheit {
        ANZAHL, EURO, PROZENT
    }

    // Eine Spalte der Tabelle (ohne die erste Spalte "Zeitraum").
    public record Spalte(String titel, Einheit einheit) {
    }

    // Eine Zeile: Beschriftung (Tag oder Monat) und je Spalte ein Wert.
    public record Zeile(String zeitraum, List<BigDecimal> werte) {
    }

    // Die letzte Spalte ist die wichtigste, sie wird im Diagramm gezeigt.
    public Spalte diagrammSpalte() {
        return spalten.get(spalten.size() - 1);
    }

    // Der Wert einer Zeile, der im Diagramm gezeigt wird.
    public BigDecimal diagrammWert(Zeile zeile) {
        return zeile.werte().get(zeile.werte().size() - 1);
    }

    // Z. B. "01.11.2026 bis 30.11.2026".
    public String zeitraumText() {
        return von.format(DATUM) + " bis " + bis.format(DATUM);
    }

    // Z. B. "Zimmerklasse: Standard".
    public String filterText() {
        return "Zimmerklasse: " + (zimmerklasse == null ? "alle" : zimmerklasse.getBezeichnung());
    }

    // Macht aus einer Zahl den Anzeigetext: "1.234,50 €", "42,5 %" oder "7".
    public static String formatiere(BigDecimal wert, Einheit einheit) {
        return switch (einheit) {
            case EURO -> NumberFormat.getCurrencyInstance(Locale.GERMANY).format(wert);
            case PROZENT -> String.format(Locale.GERMANY, "%.1f %%", wert);
            case ANZAHL -> wert.setScale(0, RoundingMode.HALF_UP).toPlainString();
        };
    }
}
