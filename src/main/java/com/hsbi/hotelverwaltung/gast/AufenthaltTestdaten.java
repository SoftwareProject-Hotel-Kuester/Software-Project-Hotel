package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

// Beispiel-Aufenthalte zum Ausprobieren der Aufenthaltshistorie. Gehört zu UC13.
// Thomas Becker (aus GastTestdaten) bekommt
//   - einen früheren Aufenthalt (ausgecheckt) und
//   - einen AKTUELLEN Aufenthalt (seit gestern, bis übermorgen) → wird in der Liste grün markiert.
// Anna Schmidt bekommt absichtlich nichts → zeigt den Hinweis "kein Aufenthalt" (E1).
//
// @EventListener(ApplicationReadyEvent.class): läuft erst, wenn die App fertig gestartet ist,
// also NACH den anderen Testdaten (Zimmer und Gäste müssen schon da sein).
// Nur einmal: Hat Thomas schon Buchungen, passiert nichts.
@Component
public class AufenthaltTestdaten {

    private static final String THOMAS_EMAIL = "thomas.becker@example.com";

    private final GastprofilRepository gastprofilRepository;
    private final AufenthaltRepository aufenthaltRepository;
    private final ZimmerRepository zimmerRepository;

    // Konstruktor: Spring übergibt die Repositories automatisch.
    public AufenthaltTestdaten(GastprofilRepository gastprofilRepository,
                               AufenthaltRepository aufenthaltRepository,
                               ZimmerRepository zimmerRepository) {
        this.gastprofilRepository = gastprofilRepository;
        this.aufenthaltRepository = aufenthaltRepository;
        this.zimmerRepository = zimmerRepository;
    }

    // Legt die Beispiel-Aufenthalte an, falls es Thomas und Zimmer 102 gibt und er noch keine Buchung hat.
    // Bekommt nichts. Gibt nichts zurück.
    @EventListener(ApplicationReadyEvent.class)
    public void aufenthalteAnlegen() {
        Optional<Gast> thomas = gastprofilRepository.findByEmailIgnoreCase(THOMAS_EMAIL);
        Optional<Zimmer> zimmer = zimmerRepository.findById(102);
        if (thomas.isEmpty() || zimmer.isEmpty()) {
            return; // Testgast oder Zimmer fehlt → nichts tun
        }
        if (!aufenthaltRepository.findByGastOrderByAnreiseDesc(thomas.get()).isEmpty()) {
            return; // schon einmal angelegt
        }

        LocalDate heute = LocalDate.now();

        // Früherer Aufenthalt vor gut zwei Monaten, schon ausgecheckt.
        Buchung frueher = new Buchung(thomas.get(), zimmer.get(),
                heute.minusDays(70), heute.minusDays(67), new BigDecimal("240.00"));
        frueher.setStatus(Buchungsstatus.AUSGECHECKT);
        aufenthaltRepository.save(frueher);

        // Aktueller Aufenthalt: seit gestern, Abreise übermorgen (Status "gebucht", Check-in kommt mit UC22).
        aufenthaltRepository.save(new Buchung(thomas.get(), zimmer.get(),
                heute.minusDays(1), heute.plusDays(2), new BigDecimal("240.00")));
    }
}
