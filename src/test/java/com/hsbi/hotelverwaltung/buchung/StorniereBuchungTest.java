// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für UC10 StorniereBuchung und die gemeinsame BuchungsSuche.
 */
class StorniereBuchungTest {

    private BuchungRepository buchungRepository;
    private GastService gastService;
    private StorniereBuchung service;

    private Gast gast;
    private Buchung gebucht;
    private Buchung eingecheckt;

    @BeforeEach
    void setUp() {
        buchungRepository = mock(BuchungRepository.class);
        gastService = mock(GastService.class);
        service = new StorniereBuchung(buchungRepository, new BuchungsSuche(buchungRepository, gastService),
                mock(MailService.class));

        gast = new Gast("anna@web.de", "Anna", "Schmidt", LocalDate.of(1990, 1, 1));
        Zimmer zimmer = new Zimmer(304, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        gebucht = new Buchung(gast, zimmer, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3), new BigDecimal("200.00"));
        eingecheckt = new Buchung(gast, zimmer, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 3), new BigDecimal("180.00"));
        eingecheckt.setStatus(Buchungsstatus.EINGECHECKT);
        // Die Buchungsnummer vergibt sonst die Datenbank. Die Stornomail braucht sie.
        ReflectionTestUtils.setField(gebucht, "buchungsNr", 1);
        ReflectionTestUtils.setField(eingecheckt, "buchungsNr", 2);

        when(buchungRepository.findById(1)).thenReturn(Optional.of(gebucht));
        when(buchungRepository.findById(2)).thenReturn(Optional.of(eingecheckt));
        when(buchungRepository.saveAndFlush(any(Buchung.class))).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    @Test
    void gebuchteBuchungWirdStorniertUndBehaeltIhrenPreis() {
        Buchung ergebnis = service.storniere(1).buchung();

        assertEquals(Buchungsstatus.STORNIERT, ergebnis.getStatus());
        assertEquals(new BigDecimal("200.00"), ergebnis.getGesamtpreis());
        verify(buchungRepository).saveAndFlush(gebucht);
    }

    @Test
    void eingecheckteBuchungKannNichtStorniertWerden() {
        IllegalStateException fehler = assertThrows(IllegalStateException.class, () -> service.storniere(2));

        assertTrue(fehler.getMessage().contains("eingecheckt"));
        verify(buchungRepository, never()).saveAndFlush(any());
    }

    @Test
    void bestaetigungsanzeigeMeldetFehlerSchonVorDemBestaetigen() {
        assertThrows(IllegalStateException.class, () -> service.zeigeBuchungZurBestaetigung(2));
    }

    @Test
    void sucheNachGastnameLiefertNurGebuchteBuchungen() {
        when(gastService.sucheGaeste("Schmidt")).thenReturn(List.of(gast));
        when(buchungRepository.findByGast(gast)).thenReturn(List.of(eingecheckt, gebucht));

        assertEquals(List.of(gebucht), service.sucheBuchung("Schmidt"));
    }

    @Test
    void sucheNachBuchungsnummer() {
        assertEquals(List.of(gebucht), service.sucheBuchung(" 1 "));
        assertEquals(List.of(), service.sucheBuchung("2"));
    }

    @Test
    void leererSuchbegriffWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> service.sucheBuchung("  "));
    }
}