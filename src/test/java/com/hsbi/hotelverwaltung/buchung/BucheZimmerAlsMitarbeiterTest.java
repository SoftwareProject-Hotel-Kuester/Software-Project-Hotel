// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.preis.Preis;
import com.hsbi.hotelverwaltung.preis.PreisRepository;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für UC08 BucheZimmerAlsMitarbeiter mit der Preisberechnung aus UC05.
 * Der PreisService ist echt, nur die Repositories sind nachgebaut (Mockito).
 *
 * Preise für Standard/Doppelzimmer: 100 € bis 16.06., ab 17.06. 120 €.
 */
class BucheZimmerAlsMitarbeiterTest {

    private static final LocalDate ANREISE = LocalDate.of(2026, 6, 15);

    private BuchungRepository buchungRepository;
    private VerfuegbarkeitService verfuegbarkeitService;
    private BucheZimmerAlsMitarbeiter service;

    private Gast gast;
    private Zimmer doppelStandard;

    @BeforeEach
    void setUp() {
        PreisRepository preisRepository = mock(PreisRepository.class);
        buchungRepository = mock(BuchungRepository.class);
        verfuegbarkeitService = mock(VerfuegbarkeitService.class);
        service = new BucheZimmerAlsMitarbeiter(mock(GastService.class), buchungRepository,
                new PreisService(preisRepository), verfuegbarkeitService);

        gast = new Gast("anna@web.de", "Anna", "Schmidt", LocalDate.of(1990, 1, 1));
        doppelStandard = new Zimmer(304, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);

        Preis alt = new Preis(Zimmerklasse.STANDARD, Belegungsart.DOPPEL, new BigDecimal("100.00"), LocalDate.of(2026, 1, 1));
        alt.beenden(LocalDate.of(2026, 6, 16));
        Preis neu = new Preis(Zimmerklasse.STANDARD, Belegungsart.DOPPEL, new BigDecimal("120.00"), LocalDate.of(2026, 6, 17));
        when(preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(Zimmerklasse.STANDARD, Belegungsart.DOPPEL))
                .thenReturn(List.of(alt, neu));

        // save gibt die übergebene Buchung zurück, wie die Datenbank
        when(buchungRepository.save(any(Buchung.class))).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    @Test
    void vorschauOhnePreiswechselZeigtGesamtpreis() {
        BuchungMitPreisen vorschau = service.erstelleBuchungsvorschau(gast, doppelStandard, ANREISE, ANREISE.plusDays(2));

        assertEquals(new BigDecimal("200.00"), vorschau.preise().gesamtpreis());
        assertEquals(2, vorschau.preise().anzahlNaechte());
        assertFalse(vorschau.preise().preisAendertSich());
        // Gespeichert wird der Preis erst mit der Buchung (UC05 Nachbedingung)
        assertNull(vorschau.buchung().getGesamtpreis());
    }

    @Test
    void vorschauMitPreiswechselZeigtJedeNachtEinzeln() {
        BuchungMitPreisen vorschau = service.erstelleBuchungsvorschau(gast, doppelStandard, ANREISE, ANREISE.plusDays(3));
        Preisaufstellung preise = vorschau.preise();

        assertTrue(preise.preisAendertSich());
        assertEquals(3, preise.naechte().size());
        assertEquals(new BigDecimal("100.00"), preise.naechte().get(0).preis());
        assertEquals(new BigDecimal("100.00"), preise.naechte().get(1).preis());
        assertEquals(LocalDate.of(2026, 6, 17), preise.naechte().get(2).nacht());
        assertEquals(new BigDecimal("120.00"), preise.naechte().get(2).preis());
        assertEquals(new BigDecimal("320.00"), preise.gesamtpreis());
    }

    @Test
    void ohneHinterlegtenPreisGibtEsKeineVorschau() {
        Zimmer premium = new Zimmer(401, 4, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);

        IllegalArgumentException fehler = assertThrows(IllegalArgumentException.class,
                () -> service.erstelleBuchungsvorschau(gast, premium, ANREISE, ANREISE.plusDays(2)));
        assertTrue(fehler.getMessage().contains("kein Preis hinterlegt"));
    }

    @Test
    void speichernLegtGesamtpreisInDerBuchungAb() {
        when(verfuegbarkeitService.istFrei(any(), any(), any())).thenReturn(true);
        BuchungMitPreisen vorschau = service.erstelleBuchungsvorschau(gast, doppelStandard, ANREISE, ANREISE.plusDays(3));

        Buchung gespeichert = service.buchungSpeichern(vorschau);

        assertEquals(new BigDecimal("320.00"), gespeichert.getGesamtpreis());
        verify(buchungRepository).save(vorschau.buchung());
    }

    @Test
    void speichernScheitertWennZimmerInzwischenBelegt() {
        when(verfuegbarkeitService.istFrei(any(), any(), any())).thenReturn(false);
        BuchungMitPreisen vorschau = service.erstelleBuchungsvorschau(gast, doppelStandard, ANREISE, ANREISE.plusDays(2));

        assertThrows(IllegalStateException.class, () -> service.buchungSpeichern(vorschau));
        verify(buchungRepository, never()).save(any());
    }
}