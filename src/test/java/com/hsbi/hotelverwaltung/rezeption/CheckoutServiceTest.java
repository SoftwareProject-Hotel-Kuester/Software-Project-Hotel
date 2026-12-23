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
import com.hsbi.hotelverwaltung.preis.PreisService;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests für CheckoutService. Gehört zu UC23 FühreCheckOutDurch.
// Prüft: Liste der eingecheckten Gäste, Check-out (Standardablauf), überfällige Gäste,
// vorzeitige Abreise mit neuem Preis (E1) und die Vorbedingungen.
//
// @SpringBootTest: startet die App mit echter Datenbank. Docker Desktop muss laufen.
// @Transactional: jeder Test wird danach zurückgerollt → Datenbank bleibt sauber.
// Eigene Testzimmer 911 und 912 auf Etage 9 und ein Gast mit @uc23-test.de → keine Überschneidung mit Testdaten.
// "heute" ist ein fester Tag in der Zukunft, damit keine anderen Testbuchungen dazwischenfunken.
// Die Preise kommen aus den Preis-Testdaten (UC03), deshalb wird der erwartete Preis
// immer mit dem PreisService berechnet statt fest eingetragen.
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@Transactional
class CheckoutServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2030, 6, 10);

    @Autowired
    private CheckoutService checkoutService;
    @Autowired
    private PreisService preisService;
    @Autowired
    private GastService gastService;
    @Autowired
    private ZimmerService zimmerService;
    @Autowired
    private ZimmerRepository zimmerRepository;
    @Autowired
    private BuchungRepository buchungRepository;

    private Gast gast;
    private Zimmer doppel;    // 911
    private Zimmer einzel;    // 912

    // Vor jedem Test: ein Gast und zwei Testzimmer (Standard).
    @BeforeEach
    void vorbereiten() {
        gast = gastService.gastprofilAnlegen(new GastDaten("Otto", "Checkout", LocalDate.of(1980, 5, 5),
                "otto@uc23-test.de", null, "Teststraße", "1", "33602", "Bielefeld", null, null), true);
        doppel = zimmerRepository.save(zimmerService.zimmerAnlegen(911, 9, Belegungsart.DOPPEL, Zimmerklasse.STANDARD));
        einzel = zimmerRepository.save(zimmerService.zimmerAnlegen(912, 9, Belegungsart.EINZEL, Zimmerklasse.STANDARD));
    }

    // Liste: nur eingecheckte Gäste, früheste Abreise zuerst (Schritt 2).
    @Test
    void eingecheckteWerdenNachAbreiseGeladen() {
        Buchung heute = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE);
        Buchung ueberfaellig = eingecheckt(einzel, HEUTE.minusDays(3), HEUTE.minusDays(1));
        Buchung spaeter = eingecheckt(doppel, HEUTE.minusDays(1), HEUTE.plusDays(2));
        Buchung nurGebucht = buchungRepository.save(new Buchung(gast, einzel, HEUTE, HEUTE.plusDays(1), new BigDecimal("100.00")));

        List<Buchung> liste = checkoutService.ladeEingecheckte();

        assertTrue(position(liste, ueberfaellig) < position(liste, heute));
        assertTrue(position(liste, heute) < position(liste, spaeter));
        assertEquals(-1, position(liste, nurGebucht));
    }

    // Standardablauf: Buchung "ausgecheckt", Zimmer "nicht belegt" und "zu reinigen" (Nachbedingung, Schritt 5).
    @Test
    void auscheckenSetztBuchungUndZimmer() {
        Buchung buchung = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE);
        BigDecimal preisVorher = buchung.getGesamtpreis();

        Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), false, HEUTE);

        assertEquals(Buchungsstatus.AUSGECHECKT, ausgecheckt.getStatus());
        assertEquals(HEUTE, ausgecheckt.getAbreise());
        assertEquals(0, preisVorher.compareTo(ausgecheckt.getGesamtpreis()));
        assertEquals(Zimmerstatus.NICHT_BELEGT, ausgecheckt.getZimmer().getZimmerstatus());
        assertEquals(Reinigungsstatus.ZU_REINIGEN, ausgecheckt.getZimmer().getReinigungsstatus());
    }

    // Vorbedingung 1: Eine nur gebuchte Buchung kann nicht ausgecheckt werden.
    @Test
    void nichtEingecheckteBuchungWirdAbgelehnt() {
        Buchung gebucht = buchungRepository.save(new Buchung(gast, einzel, HEUTE.minusDays(1), HEUTE, new BigDecimal("100.00")));

        assertThrows(IllegalStateException.class,
                () -> checkoutService.auschecken(gebucht.getBuchungsNr(), false, HEUTE));
    }

    // Schon ausgecheckt → kein zweites Mal.
    @Test
    void schonAusgecheckteBuchungWirdAbgelehnt() {
        Buchung buchung = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE);
        checkoutService.auschecken(buchung.getBuchungsNr(), false, HEUTE);

        assertThrows(IllegalStateException.class,
                () -> checkoutService.auschecken(buchung.getBuchungsNr(), false, HEUTE));
    }

    // E1: Abreise liegt in der Zukunft → ohne Verkürzen kein Check-out.
    @Test
    void vorzeitigeAbreiseOhneVerkuerzenWirdAbgelehnt() {
        Buchung buchung = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE.plusDays(3));

        assertThrows(IllegalStateException.class,
                () -> checkoutService.auschecken(buchung.getBuchungsNr(), false, HEUTE));
    }

    // E1: Aufenthalt wird auf heute verkürzt, der Preis neu berechnet (nur die Nächte bis heute).
    @Test
    void vorzeitigeAbreiseVerkuerztUndBerechnetPreisNeu() {
        Buchung buchung = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE.plusDays(3));
        BigDecimal preisVorher = buchung.getGesamtpreis();
        BigDecimal erwartet = preisService.berechnePreis(doppel, HEUTE.minusDays(2), HEUTE);

        Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), true, HEUTE);

        assertEquals(Buchungsstatus.AUSGECHECKT, ausgecheckt.getStatus());
        assertEquals(HEUTE, ausgecheckt.getAbreise());
        assertEquals(0, erwartet.compareTo(ausgecheckt.getGesamtpreis()));
        assertTrue(ausgecheckt.getGesamtpreis().compareTo(preisVorher) < 0);
        assertEquals(Zimmerstatus.NICHT_BELEGT, ausgecheckt.getZimmer().getZimmerstatus());
    }

    // E1 am Anreisetag: 0 Nächte wären kein Preis → eine Nacht wird berechnet.
    @Test
    void abreiseAmAnreisetagBerechnetEineNacht() {
        Buchung buchung = eingecheckt(einzel, HEUTE, HEUTE.plusDays(2));
        BigDecimal eineNacht = preisService.berechnePreis(einzel, HEUTE, HEUTE.plusDays(1));

        Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), true, HEUTE);

        assertEquals(HEUTE, ausgecheckt.getAbreise());
        assertEquals(0, eineNacht.compareTo(ausgecheckt.getGesamtpreis()));
    }

    // Überfällig: normaler Check-out, Abreise und Preis bleiben wie gebucht.
    @Test
    void ueberfaelligerGastBehaeltAbreiseUndPreis() {
        Buchung buchung = eingecheckt(einzel, HEUTE.minusDays(4), HEUTE.minusDays(1));
        BigDecimal preisVorher = buchung.getGesamtpreis();

        Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), false, HEUTE);

        assertEquals(Buchungsstatus.AUSGECHECKT, ausgecheckt.getStatus());
        assertEquals(HEUTE.minusDays(1), ausgecheckt.getAbreise());
        assertEquals(0, preisVorher.compareTo(ausgecheckt.getGesamtpreis()));
    }

    // Wohnt noch ein anderer eingecheckter Gast im Zimmer, bleibt es belegt.
    @Test
    void zimmerBleibtBelegtWennNochEinGastDarinIst() {
        Buchung erster = eingecheckt(doppel, HEUTE.minusDays(2), HEUTE);
        Buchung zweiter = new Buchung(gast, doppel, HEUTE.minusDays(2), HEUTE.plusDays(2), new BigDecimal("200.00"));
        zweiter.setStatus(Buchungsstatus.EINGECHECKT);
        buchungRepository.save(zweiter);

        Buchung ausgecheckt = checkoutService.auschecken(erster.getBuchungsNr(), false, HEUTE);

        assertEquals(Buchungsstatus.AUSGECHECKT, ausgecheckt.getStatus());
        assertTrue(ausgecheckt.getZimmer().istBelegt());
        assertEquals(Reinigungsstatus.GEREINIGT, ausgecheckt.getZimmer().getReinigungsstatus());
    }

    // ---------- Hilfsmethoden ----------

    // Legt einen eingecheckten Aufenthalt an, wie nach einem Check-in (UC22):
    // Zimmer "belegt", Buchung "eingecheckt", Preis vom PreisService.
    private Buchung eingecheckt(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        if (!zimmer.istBelegt()) {
            zimmer.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
            zimmer.einchecken();
            zimmerRepository.save(zimmer);
        }
        Buchung buchung = new Buchung(gast, zimmer, anreise, abreise, preisService.berechnePreis(zimmer, anreise, abreise));
        buchung.setStatus(Buchungsstatus.EINGECHECKT);
        return buchungRepository.save(buchung);
    }

    // Position einer Buchung in der Liste (-1 = nicht enthalten).
    private int position(List<Buchung> liste, Buchung gesucht) {
        for (int i = 0; i < liste.size(); i++) {
            if (liste.get(i).getBuchungsNr().equals(gesucht.getBuchungsNr())) {
                return i;
            }
        }
        return -1;
    }
}
