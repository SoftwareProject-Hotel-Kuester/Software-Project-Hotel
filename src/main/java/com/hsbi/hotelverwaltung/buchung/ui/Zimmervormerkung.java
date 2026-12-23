// Lukas
package com.hsbi.hotelverwaltung.buchung.ui;

import com.vaadin.flow.router.QueryParameters;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

// Autor: DogaHSBI (Lukas Pohlmann)
// Zimmer und Zeitraum, die von "Verfügbarkeit prüfen" (UC04) an "Neue Buchung" (UC08)
// weitergegeben werden. Sie stehen in der Adresse, z. B.
//   /buchungen/neu?anreise=2026-12-20&abreise=2026-12-23&zimmer=101
// Beide Seiten benutzen diese Klasse, damit die Namen der Parameter nur an einer Stelle stehen.
public record Zimmervormerkung(int zimmerNr, LocalDate anreise, LocalDate abreise) {

    // Für den Absender: Gibt die Vormerkung als Parameter für die Adresse zurück.
    public QueryParameters alsParameter() {
        return QueryParameters.simple(Map.of(
                "anreise", anreise.toString(),
                "abreise", abreise.toString(),
                "zimmer", String.valueOf(zimmerNr)));
    }

    // Für den Empfänger: Liest die Vormerkung aus der Adresse.
    // Gibt Optional.empty() zurück, wenn Angaben fehlen oder ungültig sind (z. B. zimmer=abc
    // oder Abreise vor Anreise). Die Adresse kann jeder von Hand ändern.
    static Optional<Zimmervormerkung> aus(QueryParameters parameter) {
        try {
            int zimmerNr = Integer.parseInt(parameter.getSingleParameter("zimmer").orElseThrow());
            LocalDate anreise = LocalDate.parse(parameter.getSingleParameter("anreise").orElseThrow());
            LocalDate abreise = LocalDate.parse(parameter.getSingleParameter("abreise").orElseThrow());
            if (!abreise.isAfter(anreise)) {
                return Optional.empty();
            }
            return Optional.of(new Zimmervormerkung(zimmerNr, anreise, abreise));
        } catch (NoSuchElementException | NumberFormatException | DateTimeParseException fehler) {
            return Optional.empty();
        }
    }
}
