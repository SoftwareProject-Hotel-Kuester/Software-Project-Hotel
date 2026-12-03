package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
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

// Beispiel-Anreisen für HEUTE und MORGEN, damit man den Check-in ausprobieren kann. Gehört zu UC22.
// Läuft bei jedem Start, legt aber pro Gast und Anreisetag nur einmal etwas an:
//   Heute, Standardablauf (freies, gereinigtes Zimmer):
//     - Lena Hoffmann, Marie Wagner, Peter Klein
//   Heute, E1:
//     - Jan de Vries in Zimmer 202 (Standard, Doppel), das noch "zu reinigen" ist
//       → Ersatzzimmer 401 (ebenfalls Standard, Doppel, gereinigt) wird angeboten
//   Morgen (erscheinen heute unter "Morgen", morgen dann unter "Heute"):
//     - Sophie Neumann, Mehmet Yılmaz
//
// Eigene Testzimmer 501 bis 506: Die übrigen Zimmer sind durch die Testdaten der anderen
// (Zimmerstatus, Belegung, Gästeportal) fast alle belegt, gesperrt oder gebucht. Damit der
// Check-in trotzdem immer etwas zum Ausprobieren hat, bekommen die Gäste oben ein Zimmer
// aus Etage 5. Ist dort keins frei, wird die Anreise einfach weggelassen.
//
// Warum Zimmer 401? In den Zimmer-Testdaten (UC01) gibt es jede Kategorie nur einmal.
// Für E1 braucht es aber ein zweites Zimmer derselben Kategorie. 401 wird über den
// ZimmerService angelegt (mit den Regeln aus UC01).
//
// @EventListener(ApplicationReadyEvent.class): läuft erst, wenn die App fertig gestartet ist,
// also NACH den Zimmer- und Gäste-Testdaten. @Order(LOWEST_PRECEDENCE): möglichst als Letztes.
@Component
public class CheckinTestdaten {

    private static final String LENA_EMAIL = "lena.hoffmann@example.com";
    private static final String JAN_EMAIL = "jan.devries@example.com";
    private static final String MARIE_EMAIL = "marie.wagner@example.com";
    private static final String PETER_EMAIL = "peter.klein@example.com";
    private static final String SOPHIE_EMAIL = "sophie.neumann@example.com";
    private static final String MEHMET_EMAIL = "mehmet.yilmaz@example.com";
    private static final int ZIMMER_UNGEREINIGT = 202;
    private static final int ZIMMER_ERSATZ = 401;
    private static final int TESTZIMMER_ETAGE = 5;

    private final GastprofilRepository gastprofilRepository;
    private final GastService gastService;
    private final PreisService preisService;
    private final CheckinRepository checkinRepository;
    private final ZimmerRepository zimmerRepository;
    private final ZimmerService zimmerService;
    private final VerfuegbarkeitService verfuegbarkeitService;

    public CheckinTestdaten(GastprofilRepository gastprofilRepository, GastService gastService,
                            PreisService preisService, CheckinRepository checkinRepository,
                            ZimmerRepository zimmerRepository, ZimmerService zimmerService,
                            VerfuegbarkeitService verfuegbarkeitService) {
        this.gastprofilRepository = gastprofilRepository;
        this.gastService = gastService;
        this.preisService = preisService;
        this.checkinRepository = checkinRepository;
        this.zimmerRepository = zimmerRepository;
        this.zimmerService = zimmerService;
        this.verfuegbarkeitService = verfuegbarkeitService;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    @Transactional
    public void anreisenAnlegen() {
        LocalDate heute = LocalDate.now();
        LocalDate morgen = heute.plusDays(1);
        ersatzzimmerVorbereiten();
        testzimmerAnlegen();
        weitereGaesteAnlegen();

        // Zuerst E1, damit Zimmer 202 nicht schon an jemand anderen vergeben ist.
        anreiseInUngereinigtesZimmer(heute);

        // Heute: Standardablauf
        anreiseInFreiesZimmer(LENA_EMAIL, heute, 3);
        anreiseInFreiesZimmer(MARIE_EMAIL, heute, 1);
        anreiseInFreiesZimmer(PETER_EMAIL, heute, 4);

        // Morgen
        anreiseInFreiesZimmer(SOPHIE_EMAIL, morgen, 2);
        anreiseInFreiesZimmer(MEHMET_EMAIL, morgen, 5);
    }

    // Legt die Testzimmer 501 bis 506 an, falls sie fehlen. Über den ZimmerService (Regeln aus UC01).
    private void testzimmerAnlegen() {
        zimmerAnlegenFallsNeu(501, Belegungsart.EINZEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(502, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(503, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
        zimmerAnlegenFallsNeu(504, Belegungsart.FAMILIE, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(505, Belegungsart.DOPPEL, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(506, Belegungsart.EINZEL, Zimmerklasse.PREMIUM);
    }

    private void zimmerAnlegenFallsNeu(int zimmerNr, Belegungsart belegungsart, Zimmerklasse klasse) {
        if (zimmerRepository.findById(zimmerNr).isEmpty()) {
            zimmerService.zimmerAnlegen(zimmerNr, TESTZIMMER_ETAGE, belegungsart, klasse);
        }
    }

    // Legt die zusätzlichen Testgäste für den Check-in an, falls es sie noch nicht gibt.
    // Über den GastService, also mit denselben Prüfungen wie bei UC11.
    private void weitereGaesteAnlegen() {
        gastAnlegenFallsNeu(new GastDaten("Marie", "Wagner", LocalDate.of(1988, 5, 17),
                MARIE_EMAIL, "0521 445566", "Lindenweg", "8", "33615", "Bielefeld", null, null));
        gastAnlegenFallsNeu(new GastDaten("Peter", "Klein", LocalDate.of(1959, 9, 2),
                PETER_EMAIL, null, "Kirchplatz", "1", "32756", "Detmold", null, "Erdgeschoss"));
        gastAnlegenFallsNeu(new GastDaten("Sophie", "Neumann", LocalDate.of(1995, 1, 23),
                SOPHIE_EMAIL, "0151 2233445", "Gartenstraße", "14", "49074", "Osnabrück", null, null));
        gastAnlegenFallsNeu(new GastDaten("Mehmet", "Yılmaz", LocalDate.of(1983, 12, 6),
                MEHMET_EMAIL, "0176 5566778", "Feldstraße", "27", "33719", "Bielefeld", null, "Nichtraucher"));
    }

    private void gastAnlegenFallsNeu(GastDaten daten) {
        if (!gastService.emailIstVergeben(daten.email())) {
            gastService.gastprofilAnlegen(daten, false);
        }
    }

    // Legt Zimmer 401 (Standard, Doppel) an, falls es fehlt, und macht es bezugsfertig.
    private void ersatzzimmerVorbereiten() {
        Optional<Zimmer> vorhanden = zimmerRepository.findById(ZIMMER_ERSATZ);
        Zimmer ersatz;
        if (vorhanden.isEmpty()) {
            ersatz = zimmerService.zimmerAnlegen(ZIMMER_ERSATZ, 4, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        } else {
            ersatz = vorhanden.get();
        }
        // Nur ändern, wenn niemand darin wohnt und es nicht gesperrt ist.
        if (!ersatz.istBelegt() && !ersatz.istGesperrt()) {
            ersatz.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
            zimmerRepository.save(ersatz);
        }
    }

    // Standardablauf: Der Gast reist am Anreisetag in ein freies, gereinigtes Zimmer an.
    // Bekommt: die E-Mail des Gastes, den Anreisetag und die Anzahl Nächte.
    private void anreiseInFreiesZimmer(String email, LocalDate anreise, int naechte) {
        Optional<Gast> gast = gastprofilRepository.findByEmailIgnoreCase(email);
        if (gast.isEmpty() || checkinRepository.existsByGastAndAnreise(gast.get(), anreise)) {
            return;
        }
        LocalDate abreise = anreise.plusDays(naechte);
        // Erstes Testzimmer (Etage 5), das im Zeitraum frei, nicht belegt und nicht gesperrt ist.
        for (Zimmer zimmer : verfuegbarkeitService.findeFreieZimmer(anreise, abreise, null, null)) {
            boolean istTestzimmer = zimmer.getEtage() == TESTZIMMER_ETAGE;
            if (istTestzimmer && !zimmer.istBelegt() && !zimmer.istGesperrt()) {
                zimmer.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
                zimmerRepository.save(zimmer);
                checkinRepository.save(new Buchung(gast.get(), zimmer, anreise, abreise,
                        preis(zimmer, anreise, abreise)));
                return;
            }
        }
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

    // E1: Jan reist heute an in Zimmer 202, das noch nicht gereinigt ist.
    private void anreiseInUngereinigtesZimmer(LocalDate heute) {
        Optional<Gast> jan = gastprofilRepository.findByEmailIgnoreCase(JAN_EMAIL);
        Optional<Zimmer> zimmer = zimmerRepository.findById(ZIMMER_UNGEREINIGT);
        if (jan.isEmpty() || zimmer.isEmpty() || checkinRepository.existsByGastAndAnreise(jan.get(), heute)) {
            return;
        }
        LocalDate abreise = heute.plusDays(2);
        Zimmer z = zimmer.get();
        if (z.istBelegt() || z.istGesperrt() || !verfuegbarkeitService.istFrei(z, heute, abreise)) {
            return; // Zimmer gerade nicht nutzbar → heute kein E1-Beispiel
        }
        z.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
        zimmerRepository.save(z);
        checkinRepository.save(new Buchung(jan.get(), z, heute, abreise, preis(z, heute, abreise)));
    }
}
