// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Buchung;

// Eine Buchung zusammen mit ihrer Preisaufstellung pro Nacht.
// UC08 gibt sie als Vorschau für die Zusammenfassung zurück (noch nicht gespeichert),
// UC09 nach dem Speichern für die Meldung mit dem neuen Gesamtpreis.
// Die Buchung selbst speichert nur den Gesamtpreis, die Aufstellung ist nur für die Anzeige.
public record BuchungMitPreisen(Buchung buchung, Preisaufstellung preise) {
}