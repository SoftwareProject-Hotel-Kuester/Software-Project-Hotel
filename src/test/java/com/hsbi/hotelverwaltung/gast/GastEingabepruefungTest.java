// Leonard
package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

// Tests für die Eingabeprüfung im GastService (pruefeEingaben).
// Gilt für alle Masken mit Gästedaten: UC11/UC12 (Mitarbeiter), UC17 (Buchen) und UC21 (Profil).
//
// Diese Tests brauchen keine Datenbank: pruefeEingaben schaut nur auf die Eingaben.
// Die Repositories sind deshalb nur Attrappen (Mocks).
class GastEingabepruefungTest {

    private GastService gastService;

    @BeforeEach
    void setUp() {
        gastService = new GastService(mock(GastprofilRepository.class), mock(BenutzerRepository.class),
                mock(GastaenderungRepository.class));
    }

    // Eine ganz normale deutsche Anschrift geht durch.
    @Test
    void gueltigeEingabenSindInOrdnung() {
        assertDoesNotThrow(() -> gastService.pruefeEingaben(
                daten("Max", "0521 123456", "Hauptstraße", "12a", "33602", "Bielefeld", null)));
    }

    // Ausländische Anschriften mit Buchstaben in der PLZ gehen auch durch.
    @Test
    void auslaendischePlzMitBuchstabenIstErlaubt() {
        assertDoesNotThrow(() -> gastService.pruefeEingaben(
                daten("Pieter", "+31 20 1234567", "Kerkstraat", "25", "1012 AB", "Amsterdam", "Niederlande")));
    }

    // Orte mit Klammern und Punkt, Namen mit Leerzeichen und Hausnummern als Bereich sind erlaubt.
    @Test
    void besondereSchreibweisenSindErlaubt() {
        assertDoesNotThrow(() -> gastService.pruefeEingaben(
                daten("Jean-Luc", "(0521) 12-34-56", "Straße des 17. Juni", "12-14", "33790", "Halle (Westf.)", "")));
    }

    // PLZ mit Buchstaben in Deutschland → Fehler.
    @Test
    void deutschePlzMitBuchstabenWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "12", "33a02", "Bielefeld", null));
    }

    // PLZ mit nur vier Ziffern in Deutschland → Fehler.
    @Test
    void deutschePlzMitVierZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "12", "3360", "Bielefeld", "Deutschland"));
    }

    // Unsinn als PLZ im Ausland → Fehler (ohne eine einzige Ziffer).
    @Test
    void auslaendischePlzOhneZifferWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "12", "abcde", "Wien", "Österreich"));
    }

    // Ziffern im Vornamen → Fehler.
    @Test
    void vornameMitZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max3", null, "Hauptstraße", "12", "33602", "Bielefeld", null));
    }

    // Ziffern im Ort → Fehler.
    @Test
    void ortMitZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "12", "33602", "Bielefeld 1", null));
    }

    // Hausnummer ohne Ziffer → Fehler.
    @Test
    void hausnummerOhneZifferWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "abc", "33602", "Bielefeld", null));
    }

    // Straße nur aus Ziffern → Fehler.
    @Test
    void strasseNurAusZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "12345", "12", "33602", "Bielefeld", null));
    }

    // Telefon mit Buchstaben → Fehler.
    @Test
    void telefonMitBuchstabenWirdAbgelehnt() {
        pruefeFehler(daten("Max", "0521 abc", "Hauptstraße", "12", "33602", "Bielefeld", null));
    }

    // Telefon mit zu wenigen Ziffern → Fehler.
    @Test
    void telefonMitZuWenigZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max", "123", "Hauptstraße", "12", "33602", "Bielefeld", null));
    }

    // Land mit Ziffern → Fehler.
    @Test
    void landMitZiffernWirdAbgelehnt() {
        pruefeFehler(daten("Max", null, "Hauptstraße", "12", "1010", "Wien", "Österreich 2"));
    }

    // E-Mail ohne richtige Endung (.de, .com ...) → Fehler.
    @Test
    void emailOhneRichtigeEndungWirdAbgelehnt() {
        GastDaten daten = new GastDaten("Max", "Muster", LocalDate.of(1990, 1, 15), "max@beispiel.1", null,
                "Hauptstraße", "12", "33602", "Bielefeld", null, null);
        pruefeFehler(daten);
    }

    // Geburtsdatum mehr als 120 Jahre zurück (z. B. 1095 statt 1995) → Fehler.
    @Test
    void geburtsdatumVorMehrAls120JahrenWirdAbgelehnt() {
        GastDaten daten = new GastDaten("Max", "Muster", LocalDate.of(1095, 1, 15), "max@beispiel.de", null,
                "Hauptstraße", "12", "33602", "Bielefeld", null, null);
        pruefeFehler(daten);
    }

    // Hilfsmethode: prüft, dass die Eingaben mit einer Fehlermeldung abgelehnt werden.
    private void pruefeFehler(GastDaten daten) {
        assertThrows(IllegalArgumentException.class, () -> gastService.pruefeEingaben(daten));
    }

    // Hilfsmethode: Eingaben mit festem Nachnamen, Geburtsdatum und E-Mail.
    // Bekommt die Felder, die sich zwischen den Tests unterscheiden.
    private static GastDaten daten(String vorname, String telefon, String strasse, String hausnummer,
                                   String plz, String ort, String land) {
        return new GastDaten(vorname, "Muster", LocalDate.of(1990, 1, 15), "max@beispiel.de", telefon,
                strasse, hausnummer, plz, ort, land, null);
    }
}
