// Ben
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
import java.util.List;
import java.util.Optional;

// Beispiel-Gäste für die Rezeption, damit man Check-in (UC22) und Check-out (UC23) ausprobieren kann.
// Läuft bei jedem Start, legt aber pro Gast und Anreisetag nur einmal etwas an.
//
// Check-in (Testzimmer 501 bis 506 auf Etage 5):
//   Heute, Standardablauf (freies, gereinigtes Zimmer):  Lena Hoffmann, Marie Wagner, Peter Klein
//   Heute, E1: Jan de Vries in Zimmer 202 (Standard, Doppel), das noch "zu reinigen" ist
//              → Ersatzzimmer 401 (ebenfalls Standard, Doppel, gereinigt) wird angeboten
//   Morgen (erscheinen heute unter "Demnächst", morgen dann unter "Heute"):  Sophie Neumann, Mehmet Yılmaz
// Check-out (Testzimmer 601 bis 603 auf Etage 6), Gäste sind schon eingecheckt:
//   Klaus Richter:  Abreise heute               → Standardablauf
//   Sabine Krüger:  Abreise war gestern         → überfällig
//   Felix Wolf:     Abreise erst in drei Tagen  → E1 vorzeitige Abreise, Preis wird neu berechnet
//
// Eigene Testzimmer: Die übrigen Zimmer sind durch die Testdaten der anderen (Zimmerstatus, Belegung,
// Gästeportal) fast alle belegt, gesperrt oder gebucht. Ist ein Zimmer gerade nicht frei,
// wird der Aufenthalt einfach weggelassen.
// Warum Zimmer 401? In den Zimmer-Testdaten (UC01) gibt es jede Kategorie nur einmal.
// Für E1 beim Check-in braucht es aber ein zweites Zimmer derselben Kategorie.
//
// @EventListener(ApplicationReadyEvent.class): läuft erst, wenn die App fertig gestartet ist,
// also NACH den Zimmer-, Preis- und Gäste-Testdaten. @Order(LOWEST_PRECEDENCE): möglichst als Letztes.
@Component
public class RezeptionTestdaten {

    private static final int ETAGE_CHECKIN = 5;
    private static final int ETAGE_CHECKOUT = 6;

    // Zusätzliche Testgäste. Lena Hoffmann und Jan de Vries gibt es schon (GastTestdaten).
    private static final List<GastDaten> GAESTE = List.of(
            new GastDaten("Marie", "Wagner", LocalDate.of(1988, 5, 17), "marie.wagner@example.com",
                    "0521 445566", "Lindenweg", "8", "33615", "Bielefeld", null, null),
            new GastDaten("Peter", "Klein", LocalDate.of(1959, 9, 2), "peter.klein@example.com",
                    null, "Kirchplatz", "1", "32756", "Detmold", null, "Erdgeschoss"),
            new GastDaten("Sophie", "Neumann", LocalDate.of(1995, 1, 23), "sophie.neumann@example.com",
                    "0151 2233445", "Gartenstraße", "14", "49074", "Osnabrück", null, null),
            new GastDaten("Mehmet", "Yılmaz", LocalDate.of(1983, 12, 6), "mehmet.yilmaz@example.com",
                    "0176 5566778", "Feldstraße", "27", "33719", "Bielefeld", null, "Nichtraucher"),
            new GastDaten("Klaus", "Richter", LocalDate.of(1970, 4, 12), "klaus.richter@example.com",
                    "0521 778899", "Ringstraße", "9", "33602", "Bielefeld", null, null),
            new GastDaten("Sabine", "Krüger", LocalDate.of(1985, 8, 30), "sabine.krueger@example.com",
                    null, "Schulweg", "3", "32049", "Herford", null, "Late Check-out gewünscht"),
            new GastDaten("Felix", "Wolf", LocalDate.of(1999, 2, 14), "felix.wolf@example.com",
                    "0160 1122334", "Bergstraße", "21", "33790", "Halle (Westf.)", null, null));

    private final GastprofilRepository gastprofilRepository;
    private final GastService gastService;
    private final PreisService preisService;
    private final CheckinRepository checkinRepository;
    private final ZimmerRepository zimmerRepository;
    private final ZimmerService zimmerService;
    private final VerfuegbarkeitService verfuegbarkeitService;

    public RezeptionTestdaten(GastprofilRepository gastprofilRepository, GastService gastService,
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
    public void anlegen() {
        LocalDate heute = LocalDate.now();

        // Testzimmer und Testgäste, falls sie fehlen. Über ZimmerService und GastService (Regeln aus UC01 und UC11).
        zimmerAnlegenFallsNeu(401, 4, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(501, ETAGE_CHECKIN, Belegungsart.EINZEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(502, ETAGE_CHECKIN, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(503, ETAGE_CHECKIN, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
        zimmerAnlegenFallsNeu(504, ETAGE_CHECKIN, Belegungsart.FAMILIE, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(505, ETAGE_CHECKIN, Belegungsart.DOPPEL, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(506, ETAGE_CHECKIN, Belegungsart.EINZEL, Zimmerklasse.PREMIUM);
        zimmerAnlegenFallsNeu(601, ETAGE_CHECKOUT, Belegungsart.EINZEL, Zimmerklasse.ECONOMY);
        zimmerAnlegenFallsNeu(602, ETAGE_CHECKOUT, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);
        zimmerAnlegenFallsNeu(603, ETAGE_CHECKOUT, Belegungsart.DOPPEL, Zimmerklasse.PREMIUM);
        for (GastDaten daten : GAESTE) {
            if (!gastService.emailIstVergeben(daten.email())) {
                gastService.gastprofilAnlegen(daten, false);
            }
        }

        // Check-in, E1: Ersatzzimmer 401 bezugsfertig machen (nur wenn niemand darin wohnt und es nicht gesperrt ist).
        Zimmer ersatz = zimmerRepository.findById(401).orElseThrow();
        if (!ersatz.istBelegt() && !ersatz.istGesperrt()) {
            ersatz.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
            zimmerRepository.save(ersatz);
        }
        // Zuerst E1, damit Zimmer 202 nicht schon an jemand anderen vergeben ist.
        zimmerRepository.findById(202).ifPresent(zimmer -> buchen("jan.devries@example.com", zimmer,
                heute, heute.plusDays(2), Reinigungsstatus.ZU_REINIGEN, false));

        // Check-in, Standardablauf: heute und morgen in ein freies Testzimmer.
        anreiseInFreiesZimmer("lena.hoffmann@example.com", heute, 3);
        anreiseInFreiesZimmer("marie.wagner@example.com", heute, 1);
        anreiseInFreiesZimmer("peter.klein@example.com", heute, 4);
        anreiseInFreiesZimmer("sophie.neumann@example.com", heute.plusDays(1), 2);
        anreiseInFreiesZimmer("mehmet.yilmaz@example.com", heute.plusDays(1), 5);

        // Check-out: Gäste, die schon eingecheckt sind (wie nach UC22).
        eingecheckt("klaus.richter@example.com", 601, heute.minusDays(3), heute);
        eingecheckt("sabine.krueger@example.com", 602, heute.minusDays(4), heute.minusDays(1));
        eingecheckt("felix.wolf@example.com", 603, heute.minusDays(2), heute.plusDays(3));
    }

    private void zimmerAnlegenFallsNeu(int zimmerNr, int etage, Belegungsart belegungsart, Zimmerklasse klasse) {
        if (zimmerRepository.findById(zimmerNr).isEmpty()) {
            zimmerService.zimmerAnlegen(zimmerNr, etage, belegungsart, klasse);
        }
    }

    // Standardablauf Check-in: erstes freies Testzimmer auf Etage 5, gereinigt.
    private void anreiseInFreiesZimmer(String email, LocalDate anreise, int naechte) {
        LocalDate abreise = anreise.plusDays(naechte);
        for (Zimmer zimmer : verfuegbarkeitService.findeFreieZimmer(anreise, abreise, null, null)) {
            if (zimmer.getEtage() == ETAGE_CHECKIN
                    && buchen(email, zimmer, anreise, abreise, Reinigungsstatus.GEREINIGT, false)) {
                return;
            }
        }
    }

    // Check-out-Beispiel: Gast ist im gewählten Testzimmer schon eingecheckt.
    private void eingecheckt(String email, int zimmerNr, LocalDate anreise, LocalDate abreise) {
        zimmerRepository.findById(zimmerNr).ifPresent(zimmer ->
                buchen(email, zimmer, anreise, abreise, Reinigungsstatus.GEREINIGT, true));
    }

    // Legt eine Buchung für den Gast an, aber nur, wenn er an diesem Tag noch keine hat und
    // das Zimmer im Zeitraum frei, nicht belegt und nicht gesperrt ist.
    // Bekommt: E-Mail des Gastes, Zimmer, Zeitraum, wie das Zimmer vorher gesetzt wird
    // (ZU_REINIGEN nur für das E1-Beispiel) und ob der Gast schon eingecheckt ist.
    // Gibt zurück: true, wenn die Buchung angelegt wurde.
    private boolean buchen(String email, Zimmer zimmer, LocalDate anreise, LocalDate abreise,
                           Reinigungsstatus reinigung, boolean schonEingecheckt) {
        Optional<Gast> gast = gastprofilRepository.findByEmailIgnoreCase(email);
        if (gast.isEmpty() || checkinRepository.existsByGastAndAnreise(gast.get(), anreise)
                || zimmer.istBelegt() || zimmer.istGesperrt() || !verfuegbarkeitService.istFrei(zimmer, anreise, abreise)) {
            return false;
        }
        Buchung buchung = new Buchung(gast.get(), zimmer, anreise, abreise, preis(zimmer, anreise, abreise));
        zimmer.reinigungsstatusAendern(reinigung);
        if (schonEingecheckt) {
            // Wie nach einem Check-in: Buchung "eingecheckt", Zimmer "belegt".
            zimmer.einchecken();
            buchung.setStatus(Buchungsstatus.EINGECHECKT);
        }
        zimmerRepository.save(zimmer);
        checkinRepository.save(buchung);
        return true;
    }

    // Preis über Simons PreisService (UC05). Fehlt ein Preis, nehmen wir 100 € pro Nacht,
    // damit die Testdaten trotzdem angelegt werden.
    private BigDecimal preis(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        try {
            return preisService.berechnePreis(zimmer, anreise, abreise);
        } catch (IllegalArgumentException keinPreis) {
            return new BigDecimal("100.00").multiply(BigDecimal.valueOf(abreise.toEpochDay() - anreise.toEpochDay()));
        }
    }
}
