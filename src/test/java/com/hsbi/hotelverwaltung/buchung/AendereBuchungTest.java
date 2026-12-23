// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.preis.Preis;
import com.hsbi.hotelverwaltung.preis.PreisRepository;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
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
 * Unit-Tests für UC09 ÄndereBuchung.
 * Ausgangslage: Buchung 1 in Zimmer 304 (Standard/Doppel) vom 15.06. bis 17.06. für 200 €.
 * Preise: 100 € bis 16.06., ab 17.06. 120 €.
 */
class AendereBuchungTest {

    private static final LocalDate ANREISE = LocalDate.of(2026, 6, 15);
    private static final LocalDate ABREISE = LocalDate.of(2026, 6, 17);

    private BuchungRepository buchungRepository;
    private ZimmerRepository zimmerRepository;
    private VerfuegbarkeitService verfuegbarkeitService;
    private BuchungsSuche buchungsSuche;
    private PreisRepository preisRepository;
    private AendereBuchung service;

    private Gast gast;
    private Zimmer zimmer304;
    private Buchung buchung;

    @BeforeEach
    void setUp() throws Exception {
        buchungRepository = mock(BuchungRepository.class);
        zimmerRepository = mock(ZimmerRepository.class);
        verfuegbarkeitService = mock(VerfuegbarkeitService.class);
        buchungsSuche = mock(BuchungsSuche.class);
        preisRepository = mock(PreisRepository.class);
        service = new AendereBuchung(buchungRepository, zimmerRepository,
                new PreisService(preisRepository), verfuegbarkeitService, buchungsSuche);

        Preis alt = new Preis(Zimmerklasse.STANDARD, Belegungsart.DOPPEL, new BigDecimal("100.00"), LocalDate.of(2026, 1, 1));
        alt.beenden(LocalDate.of(2026, 6, 16));
        Preis neu = new Preis(Zimmerklasse.STANDARD, Belegungsart.DOPPEL, new BigDecimal("120.00"), LocalDate.of(2026, 6, 17));
        when(preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(Zimmerklasse.STANDARD, Belegungsart.DOPPEL))
                .thenReturn(List.of(alt, neu));

        gast = new Gast("anna@web.de", "Anna", "Schmidt", LocalDate.of(1990, 1, 1));
        zimmer304 = new Zimmer(304, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        buchung = buchungMitNummer(1, zimmer304, ANREISE, ABREISE);
        buchung.setGesamtpreis(new BigDecimal("200.00"));

        when(buchungsSuche.lade(1)).thenReturn(buchung);
        when(buchungRepository.findByZimmer(zimmer304)).thenReturn(List.of(buchung));
        when(buchungRepository.save(any(Buchung.class))).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    /** Die Buchungsnummer vergibt sonst die Datenbank, deshalb hier per Reflection setzen. */
    private Buchung buchungMitNummer(int nr, Zimmer zimmer, LocalDate anreise, LocalDate abreise) throws Exception {
        Buchung neueBuchung = new Buchung(gast, zimmer, anreise, abreise, null);
        Field feld = Buchung.class.getDeclaredField("buchungsNr");
        feld.setAccessible(true);
        feld.set(neueBuchung, nr);
        return neueBuchung;
    }

    @Test
    void verlaengernImEigenenZimmerBerechnetPreisNeu() {
        BuchungMitPreisen ergebnis = service.aendereBuchung(1, null, ANREISE, ABREISE.plusDays(1));

        assertEquals(ABREISE.plusDays(1), buchung.getAbreise());
        assertEquals(new BigDecimal("320.00"), buchung.getGesamtpreis());
        assertTrue(ergebnis.preise().preisAendertSich());
        verify(buchungRepository).save(buchung);
    }

    @Test
    void eigenesZimmerVonAndererBuchungBelegtIstE1() throws Exception {
        Buchung andere = buchungMitNummer(2, zimmer304, ABREISE, ABREISE.plusDays(2));
        when(buchungRepository.findByZimmer(zimmer304)).thenReturn(List.of(buchung, andere));

        assertThrows(IllegalStateException.class, () -> service.aendereBuchung(1, null, ANREISE, ABREISE.plusDays(1)));
        assertEquals(ABREISE, buchung.getAbreise());
        verify(buchungRepository, never()).save(any());
    }

    @Test
    void anderesZimmerBelegtIstE1() {
        Zimmer zimmer305 = new Zimmer(305, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        when(verfuegbarkeitService.istFrei(zimmer305, ANREISE, ABREISE)).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> service.aendereBuchung(1, zimmer305, ANREISE, ABREISE));
        assertEquals(zimmer304, buchung.getZimmer());
    }

    @Test
    void ohnePreisBleibtBuchungUnveraendert() {
        Zimmer premium = new Zimmer(401, 4, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
        when(verfuegbarkeitService.istFrei(premium, ANREISE, ABREISE)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.aendereBuchung(1, premium, ANREISE, ABREISE));
        assertEquals(zimmer304, buchung.getZimmer());
        assertEquals(new BigDecimal("200.00"), buchung.getGesamtpreis());
        verify(buchungRepository, never()).save(any());
    }

    @Test
    void wechselVonDoppelStandardZuEinzelEconomyBerechnetPreisDerNeuenKategorie() {
        Zimmer zimmer101 = new Zimmer(101, 1, Belegungsart.EINZEL, Zimmerklasse.ECONOMY);
        Preis economyEinzel = new Preis(Zimmerklasse.ECONOMY, Belegungsart.EINZEL, new BigDecimal("60.00"), LocalDate.of(2026, 1, 1));
        when(preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(Zimmerklasse.ECONOMY, Belegungsart.EINZEL))
                .thenReturn(List.of(economyEinzel));
        when(verfuegbarkeitService.istFrei(zimmer101, ANREISE, ABREISE)).thenReturn(true);

        service.aendereBuchung(1, zimmer101, ANREISE, ABREISE);

        assertEquals(zimmer101, buchung.getZimmer());
        assertEquals(new BigDecimal("120.00"), buchung.getGesamtpreis());
    }

    @Test
    void freieZimmerEinerAnderenKategorieWerdenGefunden() {
        Zimmer zimmer101 = new Zimmer(101, 1, Belegungsart.EINZEL, Zimmerklasse.ECONOMY);
        when(verfuegbarkeitService.findeFreieZimmer(ANREISE, ABREISE, Belegungsart.EINZEL, Zimmerklasse.ECONOMY))
                .thenReturn(List.of(zimmer101));

        List<Zimmer> freie = service.findeFreieZimmer(1, ANREISE, ABREISE, Belegungsart.EINZEL, Zimmerklasse.ECONOMY);

        // Das eigene Zimmer 304 (Doppel/Standard) passt nicht zur Kategorie und fehlt deshalb.
        assertEquals(List.of(zimmer101), freie);
    }

    @Test
    void eigenesZimmerStehtObenWennEsZurKategoriePasst() {
        Zimmer zimmer305 = new Zimmer(305, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        // Der VerfuegbarkeitService kennt die eigene Buchung nicht und meldet 304 deshalb als belegt.
        when(verfuegbarkeitService.findeFreieZimmer(ANREISE, ABREISE, Belegungsart.DOPPEL, Zimmerklasse.STANDARD))
                .thenReturn(List.of(zimmer305));

        List<Zimmer> freie = service.findeFreieZimmer(1, ANREISE, ABREISE, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);

        assertEquals(List.of(zimmer304, zimmer305), freie);
    }

    @Test
    void preisvorschauSpeichertNichts() {
        Preisaufstellung preise = service.berechnePreis(zimmer304, ANREISE, ABREISE.plusDays(1));

        assertEquals(new BigDecimal("320.00"), preise.gesamtpreis());
        assertEquals(ABREISE, buchung.getAbreise());
        verify(buchungRepository, never()).save(any());
    }

    @Test
    void stornierteBuchungKannNichtGeaendertWerden() {
        buchung.stornieren();

        IllegalStateException fehler = assertThrows(IllegalStateException.class,
                () -> service.aendereBuchung(1, null, ANREISE, ABREISE.plusDays(1)));
        assertTrue(fehler.getMessage().contains("storniert"));
    }

    @Test
    void zimmerwechselWegenDefektBeiEingechecktemGast() {
        buchung.setStatus(Buchungsstatus.EINGECHECKT);
        zimmer304.sperren("Heizung defekt");
        Zimmer ersatz = new Zimmer(305, 3, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        ersatz.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
        when(zimmerRepository.findById(305)).thenReturn(Optional.of(ersatz));
        when(verfuegbarkeitService.istFrei(ersatz, ANREISE.plusDays(1), ABREISE)).thenReturn(true);

        Buchung ergebnis = service.wechsleZimmerWegenDefekt(1, ersatz, ANREISE.plusDays(1));

        assertEquals(ersatz, ergebnis.getZimmer());
        assertEquals(Buchungsstatus.EINGECHECKT, ergebnis.getStatus());
        assertTrue(ersatz.istBelegt());
        assertEquals(Reinigungsstatus.ZU_REINIGEN, ersatz.getReinigungsstatus());
        assertTrue(zimmer304.istGesperrt());
        // Der Gast hat den Defekt nicht verursacht: Der Preis bleibt gleich
        assertEquals(new BigDecimal("200.00"), ergebnis.getGesamtpreis());
    }
}