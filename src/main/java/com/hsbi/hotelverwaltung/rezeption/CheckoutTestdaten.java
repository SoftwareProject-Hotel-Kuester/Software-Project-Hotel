package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.gast.GastprofilRepository;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import com.hsbi.hotelverwaltung.zimmer.ZimmerService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

// Beispiel-Gäste, die gerade eingecheckt sind, damit man den Check-out ausprobieren kann. Gehört zu UC23.
//   - Klaus Richter:  Abreise heute                  → Standardablauf
//   - Sabine Krüger:  Abreise war gestern            → überfällig
//   - Felix Wolf:     Abreise erst in drei Tagen     → E1 vorzeitige Abreise, Preis wird neu berechnet
//
// Eigene Testzimmer 601 bis 603 (Etage 6), damit die Zimmer der anderen nicht angefasst werden.
// Läuft bei jedem Start, legt pro Gast und Abreisetag aber nur einmal etwas an.
// Ist das Zimmer noch belegt (z. B. weil der Gast von gestern nicht ausgecheckt wurde),
// wird der neue Aufenthalt einfach weggelassen.
//
// @EventListener(ApplicationReadyEvent.class): läuft erst, wenn die App fertig gestartet ist,
// also NACH den Zimmer-, Preis- und Gäste-Testdaten. @Order(LOWEST_PRECEDENCE): möglichst als Letztes.
@Component
public class CheckoutTestdaten {

    private static final String KLAUS_EMAIL = "klaus.richter@example.com";
    private static final String SABINE_EMAIL = "sabine.krueger@example.com";
    private static final String FELIX_EMAIL = "felix.wolf@example.com";
    private static final int TESTZIMMER_ETAGE = 6;

    private final GastprofilRepository gastprofilRepository;
    private final GastService gastService;
    private final PreisService preisService;
    private final CheckoutRepository checkoutRepository;
    private final ZimmerRepository zimmerRepository;
    private final ZimmerService zimmerService;
    private final VerfuegbarkeitService verfuegbarkeitService;

    public CheckoutTestdaten(GastprofilRepository gastprofilRepository, GastService gastService,
                             PreisService preisService, CheckoutRepository checkoutRepository,
                             ZimmerRepository zimmerRepository, ZimmerService zimmerService,
                             VerfuegbarkeitService verfuegbarkeitService) {
        this.gastprofilRepository = gastprofilRepository;
        this.gastService = gastService;
        this.preisService = preisService;
        this.checkoutRepository = checkoutRepository;
        this.zimmerRepository = zimmerRepository;
        this.zimmerService = zimmerService;
        this.verfuegbarkeitService = verfuegbarkeitService;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    @Transactional
    public void aufenthalteAnlegen() {
        LocalDate heute = LocalDate.now();
        testzimmerAnlegen();
        gaesteAnlegen();

        // Standardablauf: seit drei Nächten da, Abreise heute.
        eingecheckterAufenthalt(KLAUS_EMAIL, 601, heute.minusDays(3), heute);
        // Überfällig: Abreise war gestern.
        eingecheckterAufenthalt(SABINE_EMAIL, 602, heute.minusDays(4), heute.minusDays(1));
        // E1: seit zwei Nächten da, gebucht bis in drei Tagen.
        eingecheckterAufenthalt(FELIX_EMAIL, 603, heute.minusDays(2), heute.plusDays(3));
    }

    // Legt die Testzimmer 601 bis 603 an, falls sie fehlen. Über den ZimmerService (Regeln aus UC01).
    private void testzimmerAnlegen() {
        zimmerAnlegenFallsNeu(601, Belegungsart.EINZEL, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(602, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(603, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
    }

    private void zimmerAnlegenFallsNeu(int zimmerNr, Belegungsart belegungsart, Zimmerklasse klasse) {
        if (zimmerRepository.findById(zimmerNr).isEmpty()) {
            zimmerService.zimmerAnlegen(zimmerNr, TESTZIMMER_ETAGE, belegungsart, klasse);
        }
    }

    // Legt die Testgäste an, falls es sie noch nicht gibt. Über den GastService (Regeln aus UC11).
    private void gaesteAnlegen() {
        gastAnlegenFallsNeu(new GastDaten("Klaus", "Richter", LocalDate.of(1970, 4, 12),
                KLAUS_EMAIL, "0521 778899", "Ringstraße", "9", "33602", "Bielefeld", null, null));
        gastAnlegenFallsNeu(new GastDaten("Sabine", "Krüger", LocalDate.of(1985, 8, 30),
                SABINE_EMAIL, null, "Schulweg", "3", "32049", "Herford", null, "Late Check-out gewünscht"));
        gastAnlegenFallsNeu(new GastDaten("Felix", "Wolf", LocalDate.of(1999, 2, 14),
                FELIX_EMAIL, "0160 1122334", "Bergstraße", "21", "33790", "Halle (Westf.)", null, null));
    }

    private void gastAnlegenFallsNeu(GastDaten daten) {
        if (!gastService.emailIstVergeben(daten.email())) {
            gastService.gastprofilAnlegen(daten, false);
        }
    }

    // Legt einen eingecheckten Aufenthalt an, so wie er nach einem Check-in (UC22) aussieht:
    // Buchung "eingecheckt", Zimmer "belegt".
    // Nur wenn der Gast diesen Aufenthalt noch nicht hat und das Zimmer frei und nicht gesperrt ist.
    private void eingecheckterAufenthalt(String email, int zimmerNr, LocalDate anreise, LocalDate abreise) {
        Optional<Gast> gast = gastprofilRepository.findByEmailIgnoreCase(email);
        Optional<Zimmer> gefunden = zimmerRepository.findById(zimmerNr);
        if (gast.isEmpty() || gefunden.isEmpty() || checkoutRepository.existsByGastAndAbreise(gast.get(), abreise)) {
            return;
        }
        Zimmer zimmer = gefunden.get();
        if (zimmer.istBelegt() || zimmer.istGesperrt() || !verfuegbarkeitService.istFrei(zimmer, anreise, abreise)) {
            return; // Zimmer gerade nicht nutzbar → heute kein Beispiel für diesen Fall
        }

        // Wie beim Check-in: Zimmer muss gereinigt sein, dann "belegt".
        zimmer.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
        zimmer.einchecken();
        zimmerRepository.save(zimmer);

        Buchung buchung = new Buchung(gast.get(), zimmer, anreise, abreise, preis(zimmer, anreise, abreise));
        buchung.setStatus(Buchungsstatus.EINGECHECKT);
        checkoutRepository.save(buchung);
    }

    // Preis über Simons PreisService (UC05). Fehlt ein Preis, nehmen wir 100 € pro Nacht,
    // damit die Testdaten trotzdem angelegt werden.
    private BigDecimal preis(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        try {
            return preisService.berechnePreis(zimmer, anreise, abreise);
        } catch (IllegalArgumentException keinPreis) {
            long naechte = abreise.toEpochDay() - anreise.toEpochDay();
            return new BigDecimal("100.00").multiply(BigDecimal.valueOf(naechte));
        }
    }
}
