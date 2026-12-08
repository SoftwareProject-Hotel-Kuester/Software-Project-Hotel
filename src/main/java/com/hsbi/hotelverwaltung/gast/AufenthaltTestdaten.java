package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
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
//   - einen AKTUELLEN Aufenthalt (seit gestern eingecheckt, bis übermorgen) → wird in der Liste grün markiert.
//     Zimmer 102 wird dafür auf "belegt" gesetzt, so wie nach einem echten Check-in (UC22).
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

        // Aktueller Aufenthalt: seit gestern eingecheckt, Abreise übermorgen.
        // Nur wenn das Zimmer nicht gesperrt ist. Ist es noch nicht belegt, wird es belegt
        // (Check-in geht nur bei gereinigtem Zimmer, deshalb vorher auf "gereinigt").
        Zimmer z = zimmer.get();
        if (z.istGesperrt()) {
            return;
        }
        if (!z.istBelegt()) {
            z.reinigungsstatusAendern(Reinigungsstatus.GEREINIGT);
            z.einchecken();
            zimmerRepository.save(z);
        }
        Buchung aktuell = new Buchung(thomas.get(), z, heute.minusDays(1), heute.plusDays(2), new BigDecimal("240.00"));
        aktuell.setStatus(Buchungsstatus.EINGECHECKT);
        aufenthaltRepository.save(aktuell);
    }
}
