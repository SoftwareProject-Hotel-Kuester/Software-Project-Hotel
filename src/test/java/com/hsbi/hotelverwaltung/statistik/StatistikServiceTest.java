// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.kosten.Kostenposten;
import com.hsbi.hotelverwaltung.kosten.KostenpostenRepository;
import com.hsbi.hotelverwaltung.kosten.Kostensatz;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für die Statistik (UC31). Die Datenbankzugriffe sind nachgebaut (Mockito).
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
class StatistikServiceTest {

    private final BuchungRepository buchungen = mock(BuchungRepository.class);
    private final ZimmerRepository zimmer = mock(ZimmerRepository.class);
    private final KostenpostenRepository kosten = mock(KostenpostenRepository.class);
    private final StatistikService service = new StatistikService(buchungen, zimmer, kosten);

    private final Zimmer standard = new Zimmer(101, 1, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
    private final Zimmer premium = new Zimmer(201, 2, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
    private final Gast anna = new Gast("anna@example.com", "Anna", "A", LocalDate.of(1990, 1, 1));
    private final Gast ben = new Gast("ben@example.com", "Ben", "B", LocalDate.of(1991, 1, 1));

    private static LocalDate november(int tag) {
        return LocalDate.of(2026, 11, tag);
    }

    @BeforeEach
    void zimmerAnlegen() {
        when(zimmer.findAll()).thenReturn(List.of(standard, premium));
    }

    private void gebucht(Buchung... liste) {
        when(buchungen.findUeberschneidende(any(), any(), any())).thenReturn(List.of(liste));
    }

    private Buchung buchung(Gast gast, Zimmer z, LocalDate anreise, LocalDate abreise, String preis) {
        return new Buchung(gast, z, anreise, abreise, new BigDecimal(preis));
    }

    private static void gleich(String erwartet, BigDecimal wert) {
        assertEquals(0, new BigDecimal(erwartet).compareTo(wert), "erwartet " + erwartet + ", war " + wert);
    }

    @Test
    void auslastungIstBelegteDurchVerfuegbareNaechte() {
        // 2 Zimmer × 10 Nächte = 20 verfügbar, 5 belegt = 25 %.
        gebucht(buchung(anna, standard, november(2), november(7), "500.00"));

        Statistik s = service.erstelle(Statistikart.AUSLASTUNG, november(1), november(10), null);

        assertEquals(10, s.zeilen().size());
        gleich("5", s.gesamt().werte().get(0));
        gleich("20", s.gesamt().werte().get(1));
        gleich("25", s.gesamt().werte().get(2));
    }

    @Test
    void umsatzZaehltNurDieNaechteImZeitraum() {
        // 4 Nächte (30.10. bis 02.11.) zu 400 €, im November liegen 2 davon.
        gebucht(buchung(anna, standard, LocalDate.of(2026, 10, 30), november(3), "400.00"));

        Statistik s = service.erstelle(Statistikart.UMSATZ, november(1), november(30), null);

        gleich("2", s.gesamt().werte().get(0));
        gleich("200.00", s.gesamt().werte().get(1));
    }

    @Test
    void beimVerteilenGehenKeineCentsVerloren() {
        gebucht(buchung(anna, standard, november(1), november(4), "100.00"));

        Statistik s = service.erstelle(Statistikart.UMSATZ, november(1), november(3), null);

        BigDecimal summe = s.zeilen().stream().map(s::diagrammWert).reduce(BigDecimal.ZERO, BigDecimal::add);
        gleich("100.00", summe);
        gleich("100.00", s.diagrammWert(s.gesamt()));
    }

    @Test
    void filterNachZimmerklasse() {
        gebucht(buchung(anna, standard, november(1), november(3), "200.00"),
                buchung(ben, premium, november(1), november(2), "180.00"));

        Statistik s = service.erstelle(Statistikart.UMSATZ, november(1), november(5), Zimmerklasse.PREMIUM);

        gleich("180.00", s.diagrammWert(s.gesamt()));
    }

    @Test
    void jederGastZaehltInDerSummeNurEinmal() {
        gebucht(buchung(anna, standard, november(1), november(3), "200.00"),
                buchung(anna, standard, november(10), november(11), "100.00"),
                buchung(ben, premium, november(2), november(4), "360.00"));

        Statistik s = service.erstelle(Statistikart.GAESTE, november(1), november(30), null);

        gleich("3", s.gesamt().werte().get(0)); // Anreisen
        gleich("2", s.gesamt().werte().get(1)); // Gäste
    }

    @Test
    void langeZeitraeumeWerdenNachMonatenZusammengefasst() {
        gebucht();

        Statistik s = service.erstelle(Statistikart.UMSATZ, november(15), LocalDate.of(2027, 1, 10), null);

        assertEquals(3, s.zeilen().size());
    }

    @Test
    void kostenWerdenAnteiligNachNaechtenGerechnet() {
        // 10 Nächte × 20 € = 200 € für Standard, ausgewertet werden 5 davon.
        Kostenposten posten = new Kostenposten(november(1), november(10), Zimmerklasse.STANDARD);
        posten.berechnen(0, 10, new Kostensatz(Zimmerklasse.STANDARD,
                new BigDecimal("45.00"), new BigDecimal("20.00")));
        when(kosten.findAll()).thenReturn(List.of(posten));

        Statistik s = service.erstelle(Statistikart.KOSTEN, november(6), november(15), null);

        assertTrue(s.hatDaten());
        gleich("100.00", s.diagrammWert(s.gesamt()));
        assertEquals(2, s.hinweise().size()); // anteilig gerechnet und nicht alle Nächte abgedeckt
    }

    @Test
    void ohneBuchungenGibtEsKeineDatenUndEinenVorschlag() {
        gebucht();
        when(buchungen.findAll()).thenReturn(List.of(buchung(anna, standard, november(1), november(3), "200.00")));

        Statistik s = service.erstelle(Statistikart.UMSATZ, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 5), null);

        assertFalse(s.hatDaten());
        assertTrue(service.vorschlagBeiLeeremZeitraum(Statistikart.UMSATZ, null)
                .contains("01.11.2026 bis 02.11.2026"));
    }

    @Test
    void ungueltigerZeitraumWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class,
                () -> service.erstelle(Statistikart.UMSATZ, november(5), november(1), null));
        assertThrows(IllegalArgumentException.class,
                () -> service.erstelle(Statistikart.UMSATZ, null, november(1), null));
    }
}
