package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests für AufenthaltService. Gehört zu UC13 ZeigeAufenthaltshistorie.
// Prüft: Reihenfolge (neueste zuerst), alle Status, kein Aufenthalt (E1), unbekannte Gastnummer,
// und welche Aufenthalte als "aktuell" (grün) gelten.
//
// @SpringBootTest: startet die App mit echter Datenbank. Docker Desktop muss laufen.
// @Transactional: jeder Test wird danach zurückgerollt → Datenbank bleibt sauber.
// Die Testgäste haben eigene E-Mails (@uc13-test.de) → keine Überschneidung mit den Testdaten.
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@Transactional
class AufenthaltServiceTest {

    @Autowired
    private AufenthaltService aufenthaltService;

    // Zum Anlegen der Testgäste (über die Regeln aus UC11).
    @Autowired
    private GastService gastService;

    // Zum Anlegen der Testbuchungen und zum Laden eines Zimmers aus den Testdaten.
    @Autowired
    private BuchungRepository buchungRepository;

    @Autowired
    private ZimmerRepository zimmerRepository;

    // Alle Buchungen werden geladen, die neueste Anreise steht oben (UC13 Schritt 4).
    @Test
    void aufenthalteWerdenNeuesteZuerstGeladen() {
        Gast gast = testgast("reihenfolge@uc13-test.de");
        Zimmer zimmer = zimmer101();
        LocalDate heute = LocalDate.now();

        // Absichtlich NICHT in zeitlicher Reihenfolge speichern.
        Buchung mitte = buchungRepository.save(new Buchung(gast, zimmer, heute.minusDays(30), heute.minusDays(28), new BigDecimal("200.00")));
        Buchung alt = buchungRepository.save(new Buchung(gast, zimmer, heute.minusDays(90), heute.minusDays(87), new BigDecimal("300.00")));
        Buchung neu = buchungRepository.save(new Buchung(gast, zimmer, heute.plusDays(10), heute.plusDays(12), new BigDecimal("200.00")));

        List<Buchung> aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());

        // Prüfen: drei Aufenthalte, die späteste Anreise zuerst.
        assertEquals(3, aufenthalte.size());
        assertEquals(neu.getBuchungsNr(), aufenthalte.get(0).getBuchungsNr());
        assertEquals(mitte.getBuchungsNr(), aufenthalte.get(1).getBuchungsNr());
        assertEquals(alt.getBuchungsNr(), aufenthalte.get(2).getBuchungsNr());
    }

    // Auch stornierte und ausgecheckte Buchungen gehören zur Historie (Entscheidung: alle mit Status).
    @Test
    void aufenthalteEnthaltenAlleStatus() {
        Gast gast = testgast("status@uc13-test.de");
        Zimmer zimmer = zimmer101();
        LocalDate heute = LocalDate.now();

        Buchung ausgecheckt = new Buchung(gast, zimmer, heute.minusDays(20), heute.minusDays(18), new BigDecimal("200.00"));
        ausgecheckt.setStatus(Buchungsstatus.AUSGECHECKT);
        buchungRepository.save(ausgecheckt);

        Buchung storniert = new Buchung(gast, zimmer, heute.plusDays(5), heute.plusDays(7), new BigDecimal("200.00"));
        storniert.setStatus(Buchungsstatus.STORNIERT);
        buchungRepository.save(storniert);

        List<Buchung> aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());

        // Prüfen: beide sind dabei, mit ihrem Status.
        assertEquals(2, aufenthalte.size());
        assertEquals(Buchungsstatus.STORNIERT, aufenthalte.get(0).getStatus());
        assertEquals(Buchungsstatus.AUSGECHECKT, aufenthalte.get(1).getStatus());
    }

    // Gast ohne Buchung → leere Liste, kein Fehler (UC13 E1).
    @Test
    void gastOhneAufenthaltLiefertLeereListe() {
        Gast gast = testgast("leer@uc13-test.de");

        List<Buchung> aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());

        assertTrue(aufenthalte.isEmpty());
    }

    // Buchungen anderer Gäste tauchen nicht auf.
    @Test
    void nurBuchungenDesGewaehltenGastes() {
        Gast gast = testgast("eigener@uc13-test.de");
        Gast andererGast = testgast("fremder@uc13-test.de");
        LocalDate heute = LocalDate.now();
        buchungRepository.save(new Buchung(andererGast, zimmer101(), heute.minusDays(10), heute.minusDays(8), new BigDecimal("200.00")));

        List<Buchung> aufenthalte = aufenthaltService.ladeAufenthalte(gast.getGastNr());

        assertTrue(aufenthalte.isEmpty());
    }

    // Unbekannte Gastnummer → Fehler.
    @Test
    void unbekannteGastnummerWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> aufenthaltService.ladeAufenthalte(999999));
    }

    // Welche Aufenthalte sind "aktuell" und werden grün markiert?
    @Test
    void aktuellIstNurEinLaufenderAufenthalt() {
        Gast gast = testgast("aktuell@uc13-test.de");
        Zimmer zimmer = zimmer101();
        LocalDate heute = LocalDate.now();

        // Läuft gerade: seit gestern, bis übermorgen, gebucht → aktuell.
        Buchung laufend = new Buchung(gast, zimmer, heute.minusDays(1), heute.plusDays(2), new BigDecimal("200.00"));
        // Anreise heute → aktuell.
        Buchung anreiseHeute = new Buchung(gast, zimmer, heute, heute.plusDays(3), new BigDecimal("200.00"));
        // Abreise heute → NICHT mehr aktuell.
        Buchung abreiseHeute = new Buchung(gast, zimmer, heute.minusDays(3), heute, new BigDecimal("200.00"));
        // Liegt in der Zukunft → nicht aktuell.
        Buchung zukunft = new Buchung(gast, zimmer, heute.plusDays(5), heute.plusDays(7), new BigDecimal("200.00"));
        // Läuft zeitlich, ist aber storniert → nicht aktuell.
        Buchung storniert = new Buchung(gast, zimmer, heute.minusDays(1), heute.plusDays(2), new BigDecimal("200.00"));
        storniert.setStatus(Buchungsstatus.STORNIERT);
        // Eingecheckt → immer aktuell.
        Buchung eingecheckt = new Buchung(gast, zimmer, heute.minusDays(1), heute.plusDays(2), new BigDecimal("200.00"));
        eingecheckt.setStatus(Buchungsstatus.EINGECHECKT);

        assertTrue(aufenthaltService.istAktuell(laufend, heute));
        assertTrue(aufenthaltService.istAktuell(anreiseHeute, heute));
        assertFalse(aufenthaltService.istAktuell(abreiseHeute, heute));
        assertFalse(aufenthaltService.istAktuell(zukunft, heute));
        assertFalse(aufenthaltService.istAktuell(storniert, heute));
        assertTrue(aufenthaltService.istAktuell(eingecheckt, heute));
    }

    // ---------- Hilfsmethoden ----------

    // Legt einen gültigen Testgast an (Name gleich, E-Mail unterschiedlich; trotzDublette = true).
    private Gast testgast(String email) {
        return gastService.gastprofilAnlegen(new GastDaten("Hanna", "Historie", LocalDate.of(1988, 8, 8), email, null,
                "Teststraße", "1", "33602", "Bielefeld", null, null), true);
    }

    // Zimmer 101 aus den Zimmer-Testdaten (UC01).
    private Zimmer zimmer101() {
        return zimmerRepository.findById(101).orElseThrow();
    }
}
