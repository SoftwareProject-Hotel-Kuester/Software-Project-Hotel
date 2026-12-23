// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

// Gemeinsame Buchungssuche für UC09 ÄndereBuchung und UC10 StorniereBuchung (jeweils Schritt 3).
// Beide Use Cases suchen über Buchungsnummer oder Gastname.
// Die Gastsuche selbst übernimmt der GastService aus UC11/UC12, damit sie überall gleich funktioniert.
//
// @Component: Spring erzeugt genau ein Objekt und übergibt es den Use-Case-Klassen im Konstruktor.
@Component
public class BuchungsSuche {

    private final BuchungRepository buchungRepository;
    private final GastService gastService;

    public BuchungsSuche(BuchungRepository buchungRepository, GastService gastService) {
        this.buchungRepository = buchungRepository;
        this.gastService = gastService;
    }

    // Sucht Buchungen mit bestimmten Status über Buchungsnummer oder Gastname.
    // Bekommt: den Text aus dem Suchfeld und einen oder mehrere Status,
    //          z. B. GEBUCHT für UC10 oder GEBUCHT und EINGECHECKT für UC09.
    // Gibt zurück: die passenden Buchungen, sortiert nach Anreise (leer, wenn keine passt).
    // Wirft eine IllegalArgumentException, wenn der Suchbegriff leer ist.
    public List<Buchung> suche(String suchbegriff, Buchungsstatus... erlaubteStatus) {
        if (suchbegriff == null || suchbegriff.isBlank()) {
            throw new IllegalArgumentException("Bitte eine Buchungsnummer oder einen Gastnamen eingeben.");
        }
        String begriff = suchbegriff.trim();
        List<Buchung> treffer = new ArrayList<>();

        if (begriff.matches("\\d{1,9}")) {
            // Fall 1: nur Ziffern → Buchungsnummer
            buchungRepository.findById(Integer.parseInt(begriff)).ifPresent(treffer::add);
        } else {
            // Fall 2: Gastname → erst die Gäste finden, dann ihre Buchungen laden
            for (Gast gast : gastService.sucheGaeste(begriff)) {
                treffer.addAll(buchungRepository.findByGast(gast));
            }
        }

        // Nur Buchungen mit einem der gewünschten Status behalten, nach Anreise sortiert
        List<Buchungsstatus> erlaubt = List.of(erlaubteStatus);
        treffer.removeIf(buchung -> !erlaubt.contains(buchung.getStatus()));
        treffer.sort((a, b) -> a.getAnreise().compareTo(b.getAnreise()));
        return treffer;
    }

    // Lädt eine Buchung über ihre Nummer.
    // Bekommt: die Buchungsnummer. Gibt zurück: die Buchung mit ihrem aktuellen Stand.
    // Wirft eine IllegalArgumentException, wenn es die Buchung nicht gibt.
    public Buchung lade(Integer buchungsNr) {
        if (buchungsNr == null) {
            throw new IllegalArgumentException("Bitte eine Buchung auswählen.");
        }
        return buchungRepository.findById(buchungsNr)
                .orElseThrow(() -> new IllegalArgumentException("Es gibt keine Buchung mit der Nummer " + buchungsNr + "."));
    }
}