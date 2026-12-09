package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.GastRepository;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastMassenTestdaten;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.preis.PreisTestdaten;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import com.hsbi.hotelverwaltung.zimmer.ZimmerMassenTestdaten;
import com.hsbi.hotelverwaltung.zimmer.ZimmerTestdaten;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Legt beim Start Buchungen für die 30 Testgäste an, damit das Hotel vom 09.12.2026
 * bis 31.01.2027 gut gefüllt aussieht.
 *
 * Begriffe:
 * - Anreisetag: An jedem Tag reist mindestens ein Gast an und bleibt 2 bis 5 Nächte.
 *   Dadurch ist jede Nacht im Zeitraum belegt. An jedem zweiten Tag kommt ein weiterer Gast dazu.
 *   Das ergibt 81 Buchungen, also deutlich mehr als 5 pro Woche.
 * - Die Buchungen verteilen sich der Reihe nach auf die 36 Zimmer aus ZimmerMassenTestdaten
 *   und auf die 30 Gäste aus GastMassenTestdaten. Alle haben den Status "gebucht".
 * - Der Preis kommt aus dem PreisService, wie bei einer echten Buchung. Aufenthalte über
 *   den Jahreswechsel zeigen den Preiswechsel beim Standard-Doppelzimmer (PreisTestdaten).
 *
 * Die Buchungen stehen im Code, damit alle im Team nach einem git pull dieselben haben.
 * Gibt es für den ersten Gast schon Buchungen, wird nichts angelegt. Mehrfaches Starten schadet nicht.
 */
@Component
public class BuchungMassenTestdaten implements CommandLineRunner {

    // Erster Anreisetag und Tag der letzten Abreise (feste Daten, nicht vom heutigen Tag abhängig).
    private static final LocalDate START = LocalDate.of(2026, 12, 9);
    private static final LocalDate ENDE = LocalDate.of(2027, 1, 31);

    private final GastRepository gastRepository;
    private final ZimmerRepository zimmerRepository;
    private final BuchungRepository buchungRepository;
    private final PreisService preisService;
    private final VerfuegbarkeitService verfuegbarkeitService;

    // Die anderen Testdaten-Klassen rufen wir selbst auf, damit Gäste, Zimmer und Preise
    // sicher da sind, egal in welcher Reihenfolge Spring die Klassen startet.
    // Alle prüfen selbst, ob es ihre Daten schon gibt. Ein zweiter Aufruf schadet nicht.
    private final GastMassenTestdaten gastTestdaten;
    private final ZimmerTestdaten zimmerTestdaten;
    private final ZimmerMassenTestdaten zimmerMassenTestdaten;
    private final PreisTestdaten preisTestdaten;

    // Spring übergibt alle Objekte automatisch.
    public BuchungMassenTestdaten(GastRepository gastRepository, ZimmerRepository zimmerRepository,
                                  BuchungRepository buchungRepository, PreisService preisService,
                                  VerfuegbarkeitService verfuegbarkeitService,
                                  GastMassenTestdaten gastTestdaten, ZimmerTestdaten zimmerTestdaten,
                                  ZimmerMassenTestdaten zimmerMassenTestdaten, PreisTestdaten preisTestdaten) {
        this.gastRepository = gastRepository;
        this.zimmerRepository = zimmerRepository;
        this.buchungRepository = buchungRepository;
        this.preisService = preisService;
        this.verfuegbarkeitService = verfuegbarkeitService;
        this.gastTestdaten = gastTestdaten;
        this.zimmerTestdaten = zimmerTestdaten;
        this.zimmerMassenTestdaten = zimmerMassenTestdaten;
        this.preisTestdaten = preisTestdaten;
    }

    @Override
    public void run(String... args) {
        // Schritt 1: Gäste, Zimmer und Preise sicherstellen.
        gastTestdaten.run();
        zimmerTestdaten.run();
        zimmerMassenTestdaten.run();
        preisTestdaten.run();

        // Schritt 2: Gäste und Zimmer laden.
        List<Gast> gaeste = new ArrayList<>();
        for (String email : gastTestdaten.alleEmails()) {
            gaeste.add(gastRepository.findByEmail(email).orElseThrow());
        }

        // Schritt 3: Gibt es für den ersten Gast schon Buchungen, wurde das hier schon einmal gemacht.
        if (!buchungRepository.findByGast(gaeste.get(0)).isEmpty()) {
            return;
        }

        List<Zimmer> zimmer = new ArrayList<>();
        for (int zimmerNr : zimmerNummern()) {
            zimmer.add(zimmerRepository.findById(zimmerNr).orElseThrow());
        }

        // Schritt 4: Für jeden Tag eine Buchung, an geraden Tagen (0, 2, 4, ...) eine zweite.
        int zaehler = 0;
        for (LocalDate tag = START; tag.isBefore(ENDE); tag = tag.plusDays(1)) {
            int tagNr = (int) ChronoUnit.DAYS.between(START, tag);

            // 2, 3, 4, 5 Nächte im Wechsel.
            buche(gaeste, zimmer, zaehler++, tag, 2 + tagNr % 4);

            if (tagNr % 2 == 0) {
                // 3, 4, 5 Nächte im Wechsel.
                buche(gaeste, zimmer, zaehler++, tag, 3 + tagNr % 3);
            }
        }
    }

    // Legt eine Buchung an. Ist das gewählte Zimmer belegt (z. B. durch andere Testdaten),
    // wird das nächste Zimmer probiert. Findet sich keins, entfällt die Buchung.
    // Bekommt: Gäste, Zimmer, laufende Nummer der Buchung, Anreisetag und Anzahl der Nächte.
    private void buche(List<Gast> gaeste, List<Zimmer> zimmer, int nr, LocalDate anreise, int naechte) {
        // Die letzte Abreise ist der 31.01., längere Aufenthalte werden gekürzt.
        LocalDate abreise = anreise.plusDays(naechte);
        if (abreise.isAfter(ENDE)) {
            abreise = ENDE;
        }

        // Mit 7 durchzählen, damit nicht immer derselbe Gast hintereinander bucht.
        // 7 und 30 haben keinen gemeinsamen Teiler, so kommen alle 30 Gäste dran.
        Gast gast = gaeste.get(nr * 7 % gaeste.size());

        for (int versuch = 0; versuch < zimmer.size(); versuch++) {
            Zimmer z = zimmer.get((nr + versuch) % zimmer.size());
            if (verfuegbarkeitService.istFrei(z, anreise, abreise)) {
                Buchung buchung = new Buchung(gast, z, anreise, abreise,
                        preisService.berechnePreis(z, anreise, abreise));
                buchungRepository.save(buchung);
                return;
            }
        }
    }

    // Nummern der Zimmer aus ZimmerMassenTestdaten, so gemischt, dass nacheinander
    // verschiedene Klassen und Belegungsarten drankommen (Economy Einzel, Economy Doppel, ...).
    // Gibt zurück: die 36 Zimmernummern (111, 121, 131, 211, ..., 334).
    private List<Integer> zimmerNummern() {
        List<Integer> nummern = new ArrayList<>();
        for (int nr = 1; nr <= 4; nr++) {
            for (int klasse = 0; klasse < Zimmerklasse.values().length; klasse++) {
                for (int art = 0; art < Belegungsart.values().length; art++) {
                    nummern.add((klasse + 1) * 100 + (art + 1) * 10 + nr);
                }
            }
        }
        return nummern;
    }
}
