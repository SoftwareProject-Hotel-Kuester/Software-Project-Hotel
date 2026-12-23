// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Buchung;

// Ergebnis von UC10: die stornierte Buchung und ob die Mail an den Gast rausging.
// gastInformiert = false heißt: Buchung ist trotzdem storniert, nur die Mail fehlt.
public record Stornierung(Buchung buchung, boolean gastInformiert) {
}