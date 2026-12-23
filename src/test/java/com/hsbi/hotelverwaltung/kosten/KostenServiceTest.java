// Simon
package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Tests für UC33 ErfasseKosten: Formel, Zeitraum ohne Buchungen, ungültiger und doppelter Zeitraum,
// Berechnen nach dem Speichern und Abruf für die Statistik (UC31).
//
// @SpringBootTest: startet die App mit echter Datenbank. Docker Desktop muss laufen.
// @Transactional: Nach jedem Test wird alles zurückgenommen, die Datenbank bleibt sauber.
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@Transactional
class KostenServiceTest {

    @Autowired
    private KostenService kostenService;

    @Autowired
    private ZimmerRepository zimmerRepository;

    // Formel prüfen: 3 belegte Nächte × 45 € + 2 unbelegte Nächte × 20 € = 175 €.
    @Test
    void berechnenRechnetBelegtUndUnbelegt() {
        Kostensatz satz = new Kostensatz(Zimmerklasse.STANDARD, new BigDecimal("45.00"), new BigDecimal("20.00"));
        Kostenposten posten = new Kostenposten(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 5),
                Zimmerklasse.STANDARD);

        BigDecimal betrag = posten.berechnen(3, 2, satz);

        // compareTo statt equals, weil 175 und 175.00 für BigDecimal sonst verschieden wären.
        assertEquals(0, new BigDecimal("175.00").compareTo(betrag));
    }

    // Im Jahr 2035 gibt es keine Buchungen. Alle Nächte sind unbelegt.
    // Erwartet für Standard: Anzahl Zimmer × 10 Nächte × 20 € (Satz unbelegt aus den Testdaten).
    @Test
    void zeitraumOhneBuchungenZaehltNurUnbelegt() {
        LocalDate von = LocalDate.of(2035, 3, 1);
        LocalDate bis = LocalDate.of(2035, 3, 10);

        List<Kostenposten> posten = kostenService.kostenBerechnen(von, bis);

        // Den Posten für Standard heraussuchen.
        Kostenposten standard = null;
        for (Kostenposten einPosten : posten) {
            if (einPosten.getZimmerklasse() == Zimmerklasse.STANDARD) {
                standard = einPosten;
            }
        }

        BigDecimal erwartet = new BigDecimal("20.00").multiply(BigDecimal.valueOf(zaehleStandardZimmer() * 10));
        assertEquals(0, erwartet.compareTo(standard.getBetrag()));
    }

    // "Bis" vor "von" ist kein gültiger Zeitraum und wird abgelehnt (UC33, Schritt 4).
    @Test
    void bisVorVonWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () ->
                kostenService.kostenBerechnen(LocalDate.of(2035, 3, 10), LocalDate.of(2035, 3, 1)));
    }

    // Speichern eines Zeitraums, der sich mit einem gespeicherten überschneidet, wird abgelehnt (E1).
    // Gespeichert: 01.03.–10.03.2035. Neu: 10.03.–20.03.2035 → der 10.03. wäre doppelt.
    @Test
    void ueberschneidenderZeitraumWirdNichtGespeichert() {
        kostenService.kostenSpeichern(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 10));

        assertThrows(IllegalArgumentException.class, () ->
                kostenService.kostenSpeichern(LocalDate.of(2035, 3, 10), LocalDate.of(2035, 3, 20)));
    }

    // Berechnen geht auch für einen schon gespeicherten Zeitraum, z. B. eine Woche aus einem gespeicherten Monat.
    @Test
    void berechnenGehtAuchNachSpeichern() {
        kostenService.kostenSpeichern(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 31));

        List<Kostenposten> woche = kostenService.kostenBerechnen(LocalDate.of(2035, 3, 8), LocalDate.of(2035, 3, 14));

        assertEquals(3, woche.size());
    }

    // Die Statistik (UC31) findet gespeicherte Posten, die im Auswertungszeitraum liegen.
    @Test
    void statistikFindetGespeicherteKosten() {
        kostenService.kostenSpeichern(LocalDate.of(2035, 3, 1), LocalDate.of(2035, 3, 31));

        List<Kostenposten> imJahr = kostenService.gespeicherteKostenposten(
                LocalDate.of(2035, 1, 1), LocalDate.of(2035, 12, 31));

        assertEquals(3, imJahr.size());
    }

    // Ohne Zeitraum kann nichts berechnet werden.
    @Test
    void fehlenderZeitraumWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> kostenService.kostenBerechnen(null, null));
    }

    // Hilfsmethode: zählt die Standard-Zimmer aus den Testdaten.
    private int zaehleStandardZimmer() {
        int anzahl = 0;
        for (Zimmer zimmer : zimmerRepository.findAll()) {
            if (zimmer.getZimmerklasse() == Zimmerklasse.STANDARD) {
                anzahl++;
            }
        }
        return anzahl;
    }
}
