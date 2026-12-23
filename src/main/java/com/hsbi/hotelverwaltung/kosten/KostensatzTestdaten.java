// Simon
package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

// Legt beim Start der App die Kostensätze an. Gehört zu UC33 ErfasseKosten.
// Für das Pflegen der Kostensätze gibt es keinen eigenen Use Case.
// Deshalb stehen sie fest im Code, und alle im Team sehen dieselben Werte.
//
// @Component + CommandLineRunner: Spring ruft run(...) einmal nach dem Start auf.
@Component
public class KostensatzTestdaten implements CommandLineRunner {

    private final KostensatzRepository kostensatzRepository;

    // Spring übergibt das Repository automatisch.
    public KostensatzTestdaten(KostensatzRepository kostensatzRepository) {
        this.kostensatzRepository = kostensatzRepository;
    }

    // Legt für jede Zimmerklasse einen Kostensatz an, falls es noch keine gibt.
    // Bekommt: die Startparameter der App (brauchen wir nicht). Gibt nichts zurück.
    @Override
    public void run(String... args) {
        // Sind schon Kostensätze da, nichts tun. Sonst gäbe es sie nach jedem Neustart doppelt.
        if (kostensatzRepository.count() > 0) {
            return;
        }

        // Pro Klasse: Kosten pro Nacht belegt, Kosten pro Nacht unbelegt.
        // Je besser die Klasse, desto teurer Reinigung und Unterhalt.
        kostensatzRepository.save(new Kostensatz(Zimmerklasse.ECONOMY,
                new BigDecimal("35.00"), new BigDecimal("15.00")));
        kostensatzRepository.save(new Kostensatz(Zimmerklasse.STANDARD,
                new BigDecimal("45.00"), new BigDecimal("20.00")));
        kostensatzRepository.save(new Kostensatz(Zimmerklasse.PREMIUM,
                new BigDecimal("60.00"), new BigDecimal("25.00")));
    }
}
