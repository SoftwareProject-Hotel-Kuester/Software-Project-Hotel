// Lukas
package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheService.Treffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für die Zimmersuche (UC16). Die eingebundenen Services sind nachgebaut (Mockito).
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
class ZimmersucheServiceTest {

    private static final LocalDate ANREISE = LocalDate.of(2026, 6, 15);
    private static final LocalDate ABREISE = LocalDate.of(2026, 6, 18);

    private VerfuegbarkeitService verfuegbarkeit;
    private PreisService preise;
    private ZimmersucheService service;

    private final Zimmer einzel = new Zimmer(101, 1, Belegungsart.EINZEL, Zimmerklasse.STANDARD);
    private final Zimmer doppel = new Zimmer(204, 2, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
    private final Zimmer familie = new Zimmer(305, 3, Belegungsart.FAMILIE, Zimmerklasse.STANDARD);

    @BeforeEach
    void setUp() {
        verfuegbarkeit = mock(VerfuegbarkeitService.class);
        preise = mock(PreisService.class);
        service = new ZimmersucheService(verfuegbarkeit, preise);

        when(verfuegbarkeit.findeFreieZimmer(ANREISE, ABREISE, null, null))
                .thenReturn(List.of(einzel, doppel, familie));
        when(preise.berechnePreis(einzel, ANREISE, ABREISE)).thenReturn(new BigDecimal("150.00"));
        when(preise.berechnePreis(doppel, ANREISE, ABREISE)).thenReturn(new BigDecimal("240.00"));
        when(preise.berechnePreis(familie, ANREISE, ABREISE)).thenReturn(new BigDecimal("360.00"));
    }

    @Test
    void trefferSindNachGesamtpreisSortiert() {
        // 1 Person: nur Einzel- und Doppelzimmer, das Familienzimmer fehlt.
        List<Treffer> treffer = service.suche(ANREISE, ABREISE, 1, null);

        assertEquals(List.of(einzel, doppel), treffer.stream().map(Treffer::zimmer).toList());
    }

    @Test
    void zweiPersonenBekommenDoppelUndFamilienzimmer() {
        List<Treffer> treffer = service.suche(ANREISE, ABREISE, 2, null);

        assertEquals(List.of(doppel, familie), treffer.stream().map(Treffer::zimmer).toList());
    }

    @Test
    void personenzahlFiltertZuKleineZimmerHeraus() {
        List<Treffer> treffer = service.suche(ANREISE, ABREISE, 3, null);

        assertEquals(1, treffer.size());
        assertEquals(familie, treffer.get(0).zimmer());
    }

    @Test
    void dreiBisVierPersonenBekommenNurDasFamilienzimmer() {
        for (int personen = 3; personen <= 4; personen++) {
            List<Treffer> treffer = service.suche(ANREISE, ABREISE, personen, null);

            assertEquals(1, treffer.size(), personen + " Personen");
            assertEquals(familie, treffer.get(0).zimmer());
        }
    }

    @Test
    void mehrAlsVierPersonenWerdenAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> service.suche(ANREISE, ABREISE, 5, null));
    }

    @Test
    void zimmerOhnePreisStehenAmEndeUndHabenKeinenGesamtpreis() {
        when(preise.berechnePreis(einzel, ANREISE, ABREISE)).thenThrow(new IllegalArgumentException("kein Preis"));

        List<Treffer> treffer = service.suche(ANREISE, ABREISE, 1, null);

        Treffer letzter = treffer.get(treffer.size() - 1);
        assertEquals(einzel, letzter.zimmer());
        assertNull(letzter.gesamtpreis());
    }

    @Test
    void zimmerklasseWirdAnDieVerfuegbarkeitWeitergegeben() {
        when(verfuegbarkeit.findeFreieZimmer(ANREISE, ABREISE, null, Zimmerklasse.PREMIUM)).thenReturn(List.of());

        assertTrue(service.suche(ANREISE, ABREISE, 1, Zimmerklasse.PREMIUM).isEmpty());
    }

    @Test
    void personenzahlUnterEinsWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> service.suche(ANREISE, ABREISE, 0, null));
    }

    @Test
    void ungueltigerZeitraumWirdVonUc04Abgelehnt() {
        when(verfuegbarkeit.findeFreieZimmer(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Die Abreise muss nach der Anreise liegen."));

        assertThrows(IllegalArgumentException.class, () -> service.suche(ABREISE, ANREISE, 1, null));
    }

    @Test
    void kategorienSindNachBelegungsartUndKlasseGetrennt() {
        // 1 Person: zuerst das Einzelzimmer (wichtigste Art), danach das Doppelzimmer.
        List<ZimmersucheService.Kategorie> kategorien = service.kategorien(ANREISE, ABREISE, 1);

        assertEquals(2, kategorien.size());
        assertEquals(Zimmerklasse.STANDARD, kategorien.get(0).zimmerklasse());
        assertEquals(Belegungsart.EINZEL, kategorien.get(0).belegungsart());
        assertEquals(1, kategorien.get(0).anzahlFrei());
        assertEquals(einzel, kategorien.get(0).zimmer());
        assertEquals(Belegungsart.DOPPEL, kategorien.get(1).belegungsart());
    }
}
