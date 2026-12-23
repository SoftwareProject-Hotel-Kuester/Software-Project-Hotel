// Ben
package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.domain.Zimmerstatus;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.zimmer.ZimmerService;
import org.junit.jupiter.api.BeforeEach;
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

// Tests für CheckinService. Gehört zu UC22 FühreCheckInDurch.
// Prüft: Liste der Anreisen, Check-in (Standardablauf), Zimmer nicht gereinigt (E1),
// Ersatzzimmer (E1) und die Vorbedingungen.
//
// @SpringBootTest: startet die App mit echter Datenbank. Docker Desktop muss laufen.
// @Transactional: jeder Test wird danach zurückgerollt → Datenbank bleibt sauber.
// Eigene Testzimmer 901–903 auf Etage 9 und Gäste mit @uc22-test.de → keine Überschneidung mit Testdaten.
// "heute" ist ein fester Tag in der Zukunft, damit keine anderen Testbuchungen dazwischenfunken.
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@Transactional
class CheckinServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2030, 6, 10);

    @Autowired
    private CheckinService checkinService;
    @Autowired
    private GastService gastService;
    @Autowired
    private ZimmerService zimmerService;
    @Autowired
    private ZimmerRepository zimmerRepository;
    @Autowired
    private BuchungRepository buchungRepository;

    private Gast gast;
    private Zimmer doppelStandard;     // 901: das gebuchte Zimmer
    private Zimmer ersatzGleich;       // 902: gleiche Kategorie → möglicher Ersatz
    private Zimmer einzelStandard;     // 903: andere Belegungsart → kein Ersatz

    // Vor jedem Test: ein Gast und drei Testzimmer, alle gereinigt.
    @BeforeEach
    void vorbereiten() {
        gast = gastService.gastprofilAnlegen(new GastDaten("Carla", "Checkin", LocalDate.of(1990, 1, 1),
                "carla@uc22-test.de", null, "Teststraße", "1", "33602", "Bielefeld", null, null), true);
        doppelStandard = gereinigtesZimmer(901, Belegungsart.DOPPEL);
        ersatzGleich = gereinigtesZimmer(902, Belegungsart.DOPPEL);
        einzelStandard = gereinigtesZimmer(903, Belegungsart.EINZEL);
    }

    // Liste: heute und verspätet anreisend ja; Zukunft, vorbei, storniert nein (Schritt 2).
    @Test
    void anreisenEnthaltenHeuteUndVerspaetete() {
        Buchung heute = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));
        Buchung verspaetet = buchen(ersatzGleich, HEUTE.minusDays(1), HEUTE.plusDays(1));
        Buchung zukunft = buchen(einzelStandard, HEUTE.plusDays(1), HEUTE.plusDays(3));
        Buchung storniert = buchen(einzelStandard, HEUTE, HEUTE.plusDays(1));
        storniert.setStatus(Buchungsstatus.STORNIERT);

        List<Buchung> anreisen = checkinService.ladeAnreisen(HEUTE);

        assertTrue(enthaelt(anreisen, heute));
        assertTrue(enthaelt(anreisen, verspaetet));
        assertFalse(enthaelt(anreisen, zukunft));
        assertFalse(enthaelt(anreisen, storniert));
    }

    // Vorschau "Demnächst": morgen und übermorgen ja, heute und in drei Tagen nein.
    @Test
    void kommendeAnreisenZeigenDieNaechstenTage() {
        Buchung heute = buchen(doppelStandard, HEUTE, HEUTE.plusDays(1));
        Buchung morgen = buchen(ersatzGleich, HEUTE.plusDays(1), HEUTE.plusDays(2));
        Buchung uebermorgen = buchen(einzelStandard, HEUTE.plusDays(2), HEUTE.plusDays(4));
        Buchung spaeter = buchen(doppelStandard, HEUTE.plusDays(3), HEUTE.plusDays(5));

        List<Buchung> kommend = checkinService.ladeKommendeAnreisen(HEUTE, 2);

        assertFalse(enthaelt(kommend, heute));
        assertTrue(enthaelt(kommend, morgen));
        assertTrue(enthaelt(kommend, uebermorgen));
        assertFalse(enthaelt(kommend, spaeter));
    }

    // Standardablauf: Buchung "eingecheckt", Zimmer "belegt" (Schritt 5, Nachbedingung).
    @Test
    void eincheckenSetztBuchungUndZimmer() {
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));

        Buchung eingecheckt = checkinService.einchecken(buchung.getBuchungsNr(), null, HEUTE);

        assertEquals(Buchungsstatus.EINGECHECKT, eingecheckt.getStatus());
        assertEquals(901, eingecheckt.getZimmer().getZimmerNr());
        assertEquals(Zimmerstatus.BELEGT, eingecheckt.getZimmer().getZimmerstatus());
    }

    // E1: Zimmer nicht gereinigt → Fehler, Buchung bleibt "gebucht".
    @Test
    void ungereinigtesZimmerWirdAbgelehnt() {
        doppelStandard.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));

        assertFalse(checkinService.istBezugsfertig(doppelStandard));
        assertThrows(IllegalStateException.class,
                () -> checkinService.einchecken(buchung.getBuchungsNr(), null, HEUTE));
        assertEquals(Buchungsstatus.GEBUCHT, buchung.getStatus());
    }

    // E1: Ersatzzimmer = gleiche Klasse und Belegungsart, gereinigt, frei.
    @Test
    void ersatzzimmerHabenGleicheKategorie() {
        doppelStandard.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));

        List<Zimmer> ersatz = checkinService.findeErsatzzimmer(buchung.getBuchungsNr(), HEUTE);

        assertTrue(enthaeltZimmer(ersatz, 902));     // gleiche Kategorie
        assertFalse(enthaeltZimmer(ersatz, 901));    // das gebuchte selbst
        assertFalse(enthaeltZimmer(ersatz, 903));    // andere Belegungsart
    }

    // E1: Check-in in das Ersatzzimmer → Buchung bekommt das neue Zimmer.
    @Test
    void eincheckenInsErsatzzimmer() {
        doppelStandard.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));

        Buchung eingecheckt = checkinService.einchecken(buchung.getBuchungsNr(), ersatzGleich, HEUTE);

        assertEquals(902, eingecheckt.getZimmer().getZimmerNr());
        assertEquals(Zimmerstatus.BELEGT, ersatzGleich.getZimmerstatus());
        assertEquals(Zimmerstatus.NICHT_BELEGT, doppelStandard.getZimmerstatus());
    }

    // E1: Ersatzzimmer einer anderen Kategorie → Fehler.
    @Test
    void ersatzzimmerAndererKategorieWirdAbgelehnt() {
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));

        assertThrows(IllegalArgumentException.class,
                () -> checkinService.einchecken(buchung.getBuchungsNr(), einzelStandard, HEUTE));
    }

    // Vorbedingung: Anreise erst morgen → kein Check-in.
    @Test
    void anreiseInDerZukunftWirdAbgelehnt() {
        Buchung buchung = buchen(doppelStandard, HEUTE.plusDays(1), HEUTE.plusDays(3));

        assertThrows(IllegalStateException.class,
                () -> checkinService.einchecken(buchung.getBuchungsNr(), null, HEUTE));
    }

    // Vorbedingung: Nur "gebucht" kann eingecheckt werden, auch nicht zweimal.
    @Test
    void schonEingecheckteBuchungWirdAbgelehnt() {
        Buchung buchung = buchen(doppelStandard, HEUTE, HEUTE.plusDays(2));
        checkinService.einchecken(buchung.getBuchungsNr(), null, HEUTE);

        assertThrows(IllegalStateException.class,
                () -> checkinService.einchecken(buchung.getBuchungsNr(), null, HEUTE));
    }

    // ---------- Hilfsmethoden ----------

    // Legt ein Testzimmer (Standard) an und setzt es auf "gereinigt".
    private Zimmer gereinigtesZimmer(int zimmerNr, Belegungsart belegungsart) {
        Zimmer zimmer = zimmerService.zimmerAnlegen(zimmerNr, 9, belegungsart, Zimmerklasse.STANDARD);
        zimmer.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
        return zimmerRepository.save(zimmer);
    }

    // Legt eine gebuchte Buchung für den Testgast an.
    private Buchung buchen(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        return buchungRepository.save(new Buchung(gast, zimmer, anreise, abreise, new BigDecimal("200.00")));
    }

    private boolean enthaelt(List<Buchung> liste, Buchung gesucht) {
        for (Buchung buchung : liste) {
            if (buchung.getBuchungsNr().equals(gesucht.getBuchungsNr())) {
                return true;
            }
        }
        return false;
    }

    private boolean enthaeltZimmer(List<Zimmer> liste, int zimmerNr) {
        for (Zimmer zimmer : liste) {
            if (zimmer.getZimmerNr() == zimmerNr) {
                return true;
            }
        }
        return false;
    }
}
