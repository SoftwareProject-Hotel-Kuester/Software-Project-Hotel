// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.buchung.AendereBuchung;
import com.hsbi.hotelverwaltung.buchung.BucheZimmerAlsMitarbeiter;
import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.buchung.Preisaufstellung;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Tests für GaesteportalService. Gehört zu UC17 BucheZimmerAlsGast, UC18 ZeigeEigeneBuchungen,
// UC19 ÄndereEigeneBuchung und UC20 StorniereEigeneBuchung.
// Prüft: Buchen, Sortierung der Buchungen, Zugriff nur auf eigene Buchungen, Ändern, Stornieren.
//
// Diese Tests laufen ohne Datenbank und ohne Docker:
// Statt der echten Repositories und Services nutzen wir "Mocks" (Attrappen) von Mockito.
// mock(...) erzeugt die Attrappe, when(...).thenReturn(...) legt fest, was sie zurückgibt.
// verify(...) prüft danach, ob eine Methode der Attrappe aufgerufen wurde.
class GaesteportalServiceTest {

    // Alle Tests tun so, als wäre heute der 01.06.2027.
    private static final LocalDate HEUTE = LocalDate.of(2027, 6, 1);

    private BuchungRepository buchungRepository;
    private MailService mailService;
    private ZimmerRepository zimmerRepository;
    private BucheZimmerAlsMitarbeiter bucheZimmer;
    private AendereBuchung aendereBuchung;
    private GaesteportalService service;
    private Gast max;
    private Gast erika;
    private Zimmer zimmer;

    // @BeforeEach: läuft vor jedem Test, damit jeder Test mit frischen Objekten startet.
    @BeforeEach
    void setUp() {
        buchungRepository = mock(BuchungRepository.class);
        mailService = mock(MailService.class);
        zimmerRepository = mock(ZimmerRepository.class);
        bucheZimmer = mock(BucheZimmerAlsMitarbeiter.class);
        aendereBuchung = mock(AendereBuchung.class);
        service = new GaesteportalService(buchungRepository, mailService, zimmerRepository, bucheZimmer,
                aendereBuchung);

        max = testGast(1, "max@example.com");
        erika = testGast(2, "erika@example.com");
        zimmer = new Zimmer(202, 2, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
    }

    // Anstehende Buchungen stehen oben (nächste zuerst), vergangene unten (jüngste zuerst).
    @Test
    void anstehendeBuchungenStehenVorVergangenen() {
        Buchung vergangenAlt = testBuchung(1, max, HEUTE.minusDays(60), HEUTE.minusDays(58));
        Buchung vergangenNeu = testBuchung(2, max, HEUTE.minusDays(10), HEUTE.minusDays(8));
        Buchung anstehendSpaet = testBuchung(3, max, HEUTE.plusDays(30), HEUTE.plusDays(32));
        Buchung anstehendBald = testBuchung(4, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findByGast(max))
                .thenReturn(List.of(vergangenAlt, anstehendSpaet, vergangenNeu, anstehendBald));

        List<Buchung> ergebnis = service.eigeneBuchungen(max, HEUTE);

        assertEquals(List.of(anstehendBald, anstehendSpaet, vergangenNeu, vergangenAlt), ergebnis);
    }

    // Ein Gast, der gerade im Hotel ist (Abreise noch nicht vorbei), steht bei den anstehenden.
    @Test
    void laufenderAufenthaltZaehltAlsAnstehend() {
        Buchung laufend = testBuchung(1, max, HEUTE.minusDays(2), HEUTE.plusDays(1));
        Buchung vergangen = testBuchung(2, max, HEUTE.minusDays(10), HEUTE.minusDays(8));
        when(buchungRepository.findByGast(max)).thenReturn(List.of(vergangen, laufend));

        assertEquals(List.of(laufend, vergangen), service.eigeneBuchungen(max, HEUTE));
    }

    // UC18 E1: Ohne Buchungen ist die Liste leer.
    @Test
    void ohneBuchungenIstDieListeLeer() {
        when(buchungRepository.findByGast(max)).thenReturn(List.of());

        assertTrue(service.eigeneBuchungen(max, HEUTE).isEmpty());
    }

    // Die eigene Buchung wird geliefert.
    @Test
    void eigeneBuchungWirdGeliefert() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));

        assertSame(buchung, service.eigeneBuchung(max, 7));
    }

    // Eine fremde Buchung wird nicht geliefert, auch wenn man ihre Nummer kennt.
    @Test
    void fremdeBuchungWirdNichtGeliefert() {
        Buchung vonErika = testBuchung(7, erika, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(vonErika));

        assertThrows(BuchungNichtGefundenException.class, () -> service.eigeneBuchung(max, 7));
    }

    // Eine Buchungsnummer, die es nicht gibt, führt zum selben Fehler.
    @Test
    void unbekannteBuchungWirdNichtGeliefert() {
        when(buchungRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(BuchungNichtGefundenException.class, () -> service.eigeneBuchung(max, 99));
    }

    // Ändern/Stornieren (UC19, UC20) nur bei anstehenden Buchungen mit Status "gebucht".
    @Test
    void nurAnstehendeGebuchteBuchungenSindAenderbar() {
        Buchung anstehend = testBuchung(1, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        Buchung anreiseHeute = testBuchung(2, max, HEUTE, HEUTE.plusDays(2));
        Buchung storniert = testBuchung(3, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        storniert.setStatus(Buchungsstatus.STORNIERT);

        assertTrue(anstehend.kannVomGastGeaendertWerden(HEUTE));
        assertFalse(anreiseHeute.kannVomGastGeaendertWerden(HEUTE));
        assertFalse(storniert.kannVomGastGeaendertWerden(HEUTE));
    }

    // UC20: Eigene, anstehende Buchung wird storniert, gespeichert und per Mail bestätigt.
    @Test
    void eigeneBuchungWirdStorniert() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));

        service.eigeneBuchungStornieren(max, 7, HEUTE);

        assertEquals(Buchungsstatus.STORNIERT, buchung.getStatus());
        verify(buchungRepository).save(buchung);
        verify(mailService).sendeStornobestaetigung("max@example.com", "Test", 7, 202,
                "06.06.2027 bis 08.06.2027");
    }

    // UC20: Eine fremde Buchung darf nicht storniert werden. Es wird nichts gespeichert und keine Mail verschickt.
    @Test
    void fremdeBuchungKannNichtStorniertWerden() {
        Buchung vonErika = testBuchung(7, erika, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(vonErika));

        assertThrows(BuchungNichtGefundenException.class, () -> service.eigeneBuchungStornieren(max, 7, HEUTE));
        assertEquals(Buchungsstatus.GEBUCHT, vonErika.getStatus());
        verify(buchungRepository, never()).save(any());
        verifyNoInteractions(mailService);
    }

    // UC20 Vorbedingung: Ist die Anreise heute (oder schon vorbei), geht online stornieren nicht mehr.
    @Test
    void buchungMitAnreiseHeuteKannNichtStorniertWerden() {
        Buchung anreiseHeute = testBuchung(7, max, HEUTE, HEUTE.plusDays(2));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(anreiseHeute));

        assertThrows(IllegalStateException.class, () -> service.eigeneBuchungStornieren(max, 7, HEUTE));
        assertEquals(Buchungsstatus.GEBUCHT, anreiseHeute.getStatus());
        verifyNoInteractions(mailService);
    }

    // UC20 E1: Eine eingecheckte Buchung kann der Gast nicht selbst stornieren.
    @Test
    void eingecheckteBuchungKannNichtStorniertWerden() {
        Buchung eingecheckt = testBuchung(7, max, HEUTE.minusDays(1), HEUTE.plusDays(2));
        eingecheckt.setStatus(Buchungsstatus.EINGECHECKT);
        when(buchungRepository.findById(7)).thenReturn(Optional.of(eingecheckt));

        assertThrows(IllegalStateException.class, () -> service.eigeneBuchungStornieren(max, 7, HEUTE));
        assertEquals(Buchungsstatus.EINGECHECKT, eingecheckt.getStatus());
    }

    // Die Methode stornieren() in Buchung: Eine schon stornierte Buchung kann man nicht noch mal stornieren.
    @Test
    void stornierteBuchungKannNichtNochmalStorniertWerden() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        buchung.stornieren();

        assertEquals(Buchungsstatus.STORNIERT, buchung.getStatus());
        assertThrows(IllegalStateException.class, () -> buchung.stornieren());
    }

    // UC17: Die Vorschau kommt aus UC08 (BucheZimmerAlsMitarbeiter) und wird nicht gespeichert.
    @Test
    void buchungsvorschauWirdErstellt() {
        BuchungMitPreisen vorschau = testVorschau(HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(zimmerRepository.findById(202)).thenReturn(Optional.of(zimmer));
        when(bucheZimmer.erstelleBuchungsvorschau(max, zimmer, HEUTE.plusDays(5), HEUTE.plusDays(7)))
                .thenReturn(vorschau);

        assertSame(vorschau, service.buchungsvorschau(max, 202, HEUTE.plusDays(5), HEUTE.plusDays(7), HEUTE));
        verify(buchungRepository, never()).save(any());
    }

    // UC17: Ein Zimmer, das es nicht gibt (z. B. Adresse von Hand geändert), führt zu einem Fehler.
    @Test
    void unbekanntesZimmerKannNichtGebuchtWerden() {
        when(zimmerRepository.findById(999)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.buchungsvorschau(max, 999, HEUTE.plusDays(5), HEUTE.plusDays(7), HEUTE));
    }

    // UC17: Eine Anreise in der Vergangenheit kann man nicht buchen.
    @Test
    void anreiseInDerVergangenheitKannNichtGebuchtWerden() {
        when(zimmerRepository.findById(202)).thenReturn(Optional.of(zimmer));

        assertThrows(IllegalArgumentException.class,
                () -> service.buchungsvorschau(max, 202, HEUTE.minusDays(1), HEUTE.plusDays(2), HEUTE));
        verifyNoInteractions(bucheZimmer);
    }

    // UC17 Schritt 4 bis 6: Buchung wird gespeichert und per E-Mail bestätigt.
    @Test
    void zimmerBuchenSpeichertUndSchicktMail() {
        BuchungMitPreisen vorschau = testVorschau(HEUTE.plusDays(5), HEUTE.plusDays(7));
        Buchung gespeichert = testBuchung(12, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(bucheZimmer.buchungSpeichern(vorschau)).thenReturn(gespeichert);

        assertSame(gespeichert, service.zimmerBuchen(vorschau));
        verify(mailService).sendeBuchungsbestaetigung(eq("max@example.com"), eq("Test"), eq(12), eq(202),
                eq("06.06.2027 bis 08.06.2027"), anyString());
    }

    // UC17 E2: Das Zimmer wurde inzwischen vergeben. Dann gibt es einen Fehler und keine Mail.
    @Test
    void vergebenesZimmerWirdNichtGebucht() {
        BuchungMitPreisen vorschau = testVorschau(HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(bucheZimmer.buchungSpeichern(vorschau))
                .thenThrow(new IllegalStateException("Zimmer 202 ist inzwischen nicht mehr frei."));

        assertThrows(IllegalStateException.class, () -> service.zimmerBuchen(vorschau));
        verifyNoInteractions(mailService);
    }

    // UC19 Schritt 4 und 5: Zimmer ist im neuen Zeitraum frei, der neue Preis wird berechnet.
    @Test
    void aenderungPruefenLiefertNeuenPreis() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        LocalDate neueAnreise = HEUTE.plusDays(10);
        LocalDate neueAbreise = HEUTE.plusDays(13);
        Preisaufstellung neuerPreis = new Preisaufstellung(List.of(), new BigDecimal("360.00"));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));
        when(aendereBuchung.findeFreieZimmer(7, neueAnreise, neueAbreise, Belegungsart.DOPPEL, Zimmerklasse.STANDARD))
                .thenReturn(List.of(zimmer));
        when(aendereBuchung.berechnePreis(zimmer, neueAnreise, neueAbreise)).thenReturn(neuerPreis);

        assertSame(neuerPreis, service.aenderungPruefen(max, 7, neueAnreise, neueAbreise, HEUTE));
        verify(buchungRepository, never()).save(any());
    }

    // UC19 E1: Das Zimmer ist im neuen Zeitraum nicht frei.
    @Test
    void aenderungPruefenMeldetBelegtesZimmer() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        LocalDate neueAnreise = HEUTE.plusDays(10);
        LocalDate neueAbreise = HEUTE.plusDays(13);
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));
        when(aendereBuchung.findeFreieZimmer(7, neueAnreise, neueAbreise, Belegungsart.DOPPEL, Zimmerklasse.STANDARD))
                .thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> service.aenderungPruefen(max, 7, neueAnreise, neueAbreise, HEUTE));
    }

    // UC19: Eine fremde Buchung darf man nicht ändern.
    @Test
    void fremdeBuchungKannNichtGeaendertWerden() {
        Buchung vonErika = testBuchung(7, erika, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(vonErika));

        assertThrows(BuchungNichtGefundenException.class,
                () -> service.aenderungSpeichern(max, 7, HEUTE.plusDays(10), HEUTE.plusDays(12), HEUTE));
        verifyNoInteractions(aendereBuchung);
        verifyNoInteractions(mailService);
    }

    // UC19: Die neue Anreise darf nicht heute oder in der Vergangenheit liegen.
    @Test
    void neueAnreiseMussInDerZukunftLiegen() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));

        assertThrows(IllegalArgumentException.class,
                () -> service.aenderungPruefen(max, 7, HEUTE, HEUTE.plusDays(2), HEUTE));
        verifyNoInteractions(aendereBuchung);
    }

    // UC19 Vorbedingung: Eine eingecheckte Buchung kann der Gast nicht mehr ändern.
    @Test
    void eingecheckteBuchungKannNichtGeaendertWerden() {
        Buchung eingecheckt = testBuchung(7, max, HEUTE.minusDays(1), HEUTE.plusDays(2));
        eingecheckt.setStatus(Buchungsstatus.EINGECHECKT);
        when(buchungRepository.findById(7)).thenReturn(Optional.of(eingecheckt));

        assertThrows(IllegalStateException.class,
                () -> service.aenderungSpeichern(max, 7, HEUTE.plusDays(10), HEUTE.plusDays(12), HEUTE));
        verifyNoInteractions(aendereBuchung);
    }

    // UC19 Schritt 6 und 7: Änderung wird über UC09 gespeichert und per E-Mail bestätigt.
    @Test
    void aenderungSpeichernSchicktMail() {
        Buchung buchung = testBuchung(7, max, HEUTE.plusDays(5), HEUTE.plusDays(7));
        LocalDate neueAnreise = HEUTE.plusDays(10);
        LocalDate neueAbreise = HEUTE.plusDays(13);
        Buchung geaendert = testBuchung(7, max, neueAnreise, neueAbreise);
        when(buchungRepository.findById(7)).thenReturn(Optional.of(buchung));
        when(aendereBuchung.aendereBuchung(7, null, neueAnreise, neueAbreise))
                .thenReturn(new BuchungMitPreisen(geaendert, new Preisaufstellung(List.of(), new BigDecimal("300.00"))));

        assertSame(geaendert, service.aenderungSpeichern(max, 7, neueAnreise, neueAbreise, HEUTE));
        verify(mailService).sendeAenderungsbestaetigung(eq("max@example.com"), eq("Test"), eq(7), eq(202),
                eq("11.06.2027 bis 14.06.2027"), anyString());
    }

    // Hilfsmethode: ungespeicherte Buchung von Max mit Preisaufstellung, wie sie UC08 liefert.
    private BuchungMitPreisen testVorschau(LocalDate anreise, LocalDate abreise) {
        Buchung buchung = new Buchung(max, zimmer, anreise, abreise, null);
        return new BuchungMitPreisen(buchung, new Preisaufstellung(List.of(), new BigDecimal("240.00")));
    }

    // Hilfsmethode: Gast mit fester Nummer erzeugen.
    // Die Nummer vergibt sonst die Datenbank. Ohne Datenbank setzen wir sie
    // mit ReflectionTestUtils direkt in das private Feld "benutzerId".
    private static Gast testGast(Integer nummer, String email) {
        Gast gast = new Gast(email, "Test", "Gast", LocalDate.of(1990, 1, 1));
        ReflectionTestUtils.setField(gast, "benutzerId", nummer);
        return gast;
    }

    // Hilfsmethode: Buchung mit fester Buchungsnummer erzeugen.
    private Buchung testBuchung(Integer nummer, Gast gast, LocalDate anreise, LocalDate abreise) {
        Buchung buchung = new Buchung(gast, zimmer, anreise, abreise, new BigDecimal("100.00"));
        ReflectionTestUtils.setField(buchung, "buchungsNr", nummer);
        return buchung;
    }
}
