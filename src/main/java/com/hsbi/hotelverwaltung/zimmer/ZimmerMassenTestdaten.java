package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Legt beim Start weitere Zimmer an, damit es von jeder Kombination aus
 * Zimmerklasse und Belegungsart mindestens 5 Zimmer gibt (3 Klassen x 3 Arten = 9 Kombinationen).
 *
 * Begriffe:
 * - ZimmerTestdaten legt pro Kombination schon ein Zimmer an (101 bis 303).
 *   Hier kommen pro Kombination 4 weitere dazu, zusammen also 5. Insgesamt 36 neue Zimmer.
 * - Die Nummer sagt, wo das Zimmer liegt: Die erste Ziffer ist die Etage (1 Economy, 2 Standard, 3 Premium),
 *   die zweite die Belegungsart (1 Einzel, 2 Doppel, 3 Familie), die dritte zählt von 1 bis 4.
 *   Beispiel: 223 ist das dritte neue Doppelzimmer der Klasse Standard auf Etage 2.
 *
 * Jedes Zimmer wird einzeln geprüft: Gibt es die Nummer schon, wird es übersprungen.
 * Darum ist die Reihenfolge der Testdaten-Klassen egal und mehrfaches Starten schadet nicht.
 */
@Component
public class ZimmerMassenTestdaten implements CommandLineRunner {

    // So viele neue Zimmer pro Kombination (das erste Zimmer legt ZimmerTestdaten an).
    private static final int NEUE_ZIMMER_PRO_KOMBINATION = 4;

    // Über den Service anlegen, damit auch hier die Regeln aus UC01 gelten.
    private final ZimmerService zimmerService;

    // Spring übergibt den ZimmerService automatisch.
    public ZimmerMassenTestdaten(ZimmerService zimmerService) {
        this.zimmerService = zimmerService;
    }

    @Override
    public void run(String... args) {
        // Etage 1 bis 3 gehört zu Economy, Standard, Premium (wie in ZimmerTestdaten).
        Zimmerklasse[] klassen = Zimmerklasse.values();
        Belegungsart[] arten = Belegungsart.values();

        for (int k = 0; k < klassen.length; k++) {
            int etage = k + 1;
            for (int a = 0; a < arten.length; a++) {
                for (int nr = 1; nr <= NEUE_ZIMMER_PRO_KOMBINATION; nr++) {
                    // Etage 2, Doppel (a = 1), dritte Nummer: 200 + 20 + 3 = 223.
                    int zimmerNr = etage * 100 + (a + 1) * 10 + nr;
                    if (!zimmerService.zimmerNummerIstVergeben(zimmerNr)) {
                        zimmerService.zimmerAnlegen(zimmerNr, etage, arten[a], klassen[k]);
                    }
                }
            }
        }
    }
}
