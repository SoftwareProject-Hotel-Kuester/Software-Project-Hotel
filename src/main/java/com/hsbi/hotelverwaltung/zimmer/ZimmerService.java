package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Fachregeln rund um Zimmer. Gehört zu UC01 LegeZimmerAn, UC02 ÄndereZimmer und UC34 LöscheZimmer.
// @Service: Spring erzeugt genau ein Objekt dieser Klasse und gibt es jeder Klasse, die es braucht.
@Service
public class ZimmerService {

    private final ZimmerRepository zimmerRepository;

    // Für die Buchungen eines Zimmers (UC02 Schritt 6 und Löschen).
    private final BuchungRepository buchungRepository;

    // Spring übergibt die Repositories automatisch.
    public ZimmerService(ZimmerRepository zimmerRepository, BuchungRepository buchungRepository) {
        this.zimmerRepository = zimmerRepository;
        this.buchungRepository = buchungRepository;
    }

    // Gibt true zurück, wenn die Zimmernummer schon vergeben ist (UC01, Schritt 4).
    public boolean zimmerNummerIstVergeben(int zimmerNr) {
        return zimmerRepository.existsById(zimmerNr);
    }

    // Legt ein neues Zimmer an, speichert es und gibt es zurück (UC01).
    // Wirft eine IllegalArgumentException bei ungültigen Eingaben oder vergebener Nummer (UC01, E1).
    public Zimmer zimmerAnlegen(int zimmerNr, int etage, Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
        // Schritt 1: Eingaben prüfen (UC01, Schritt 3).
        pruefePflichtfelder(zimmerNr, etage, belegungsart, zimmerklasse);

        // Schritt 2: Jede Nummer nur einmal, sonst wären Buchungen nicht eindeutig (UC01, Schritt 4).
        if (zimmerNummerIstVergeben(zimmerNr)) {
            throw new IllegalArgumentException("Die Zimmernummer " + zimmerNr + " ist bereits vergeben.");
        }

        // Schritt 3: Zimmer erzeugen (Status "nicht belegt" und "zu reinigen") und speichern.
        Zimmer neuesZimmer = new Zimmer(zimmerNr, etage, belegungsart, zimmerklasse);
        return zimmerRepository.save(neuesZimmer);
    }

    // Prüft die Eingaben für ein neues Zimmer (UC01, Schritt 3).
    // Wirft eine IllegalArgumentException, wenn eine Eingabe ungültig ist.
    private void pruefePflichtfelder(int zimmerNr, int etage, Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
        if (zimmerNr <= 0) {
            throw new IllegalArgumentException("Die Zimmernummer muss größer als 0 sein.");
        }
        // Etage 0 ist das Erdgeschoss, Kellerzimmer gibt es nicht.
        if (etage < 0) {
            throw new IllegalArgumentException("Die Etage darf nicht kleiner als 0 sein.");
        }
        // Ohne Belegungsart und Klasse kann später kein Preis berechnet werden (UC05).
        if (belegungsart == null) {
            throw new IllegalArgumentException("Bitte eine Belegungsart auswählen.");
        }
        if (zimmerklasse == null) {
            throw new IllegalArgumentException("Bitte eine Zimmerklasse auswählen.");
        }
    }

    // Gibt alle Zimmer zurück, sortiert nach Zimmernummer (sonst wäre die Reihenfolge zufällig).
    public List<Zimmer> alleZimmer() {
        return zimmerRepository.findAll(Sort.by("zimmerNr"));
    }

    // Ändert Belegungsart und Klasse eines Zimmers (UC02) und gibt es zurück.
    // Nummer und Etage bleiben: Die Nummer ist der Schlüssel, an dem die Buchungen hängen.
    // Wirft eine IllegalArgumentException, wenn es das Zimmer nicht gibt oder eine Auswahl fehlt.
    public Zimmer zimmerAendern(int zimmerNr, Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
        // Schritt 1: Pflichtauswahl prüfen (UC02, Schritt 5).
        if (belegungsart == null) {
            throw new IllegalArgumentException("Bitte eine Belegungsart auswählen.");
        }
        if (zimmerklasse == null) {
            throw new IllegalArgumentException("Bitte eine Zimmerklasse auswählen.");
        }

        // Schritt 2: Laden und ändern. Bestehende Buchungen behalten ihren gespeicherten Preis.
        Zimmer zimmer = ladeZimmer(zimmerNr);
        zimmer.setBelegungsart(belegungsart);
        zimmer.setZimmerklasse(zimmerklasse);

        // Schritt 3: Speichern (UC02, Schritt 7).
        return zimmerRepository.save(zimmer);
    }

    // Gibt die künftigen Buchungen eines Zimmers zurück (UC02, Schritt 6):
    // gebucht oder eingecheckt und Abreise heute oder später. Stornierte und ausgecheckte sind vorbei.
    // Wirft eine IllegalArgumentException, wenn es das Zimmer nicht gibt.
    public List<Buchung> kuenftigeBuchungen(int zimmerNr) {
        Zimmer zimmer = ladeZimmer(zimmerNr);
        List<Buchung> alleBuchungen = buchungRepository.findByZimmer(zimmer);
        List<Buchung> kuenftigeBuchungen = new ArrayList<>();
        LocalDate heute = LocalDate.now();

        for (Buchung buchung : alleBuchungen) {
            boolean istGebuchtOderEingecheckt = buchung.getStatus() == Buchungsstatus.GEBUCHT
                    || buchung.getStatus() == Buchungsstatus.EINGECHECKT;
            if (istGebuchtOderEingecheckt && buchung.istAnstehend(heute)) {
                kuenftigeBuchungen.add(buchung);
            }
        }
        return kuenftigeBuchungen;
    }

    // Löscht ein Zimmer (UC34, Schritte 6 und 7).
    // Belegte Zimmer und Zimmer mit Buchungen dürfen nicht gelöscht werden (UC34, E1),
    // sonst gingen Buchungs- und Rechnungsdaten verloren. Solche Zimmer sperrt man (UC26).
    // Wirft eine IllegalArgumentException, wenn das Zimmer nicht gelöscht werden darf.
    public void zimmerLoeschen(int zimmerNr) {
        Zimmer zimmer = ladeZimmer(zimmerNr);

        // Schritt 1: Kein Löschen, solange ein Gast darin wohnt.
        if (zimmer.istBelegt()) {
            throw new IllegalArgumentException("Zimmer " + zimmerNr + " ist belegt und kann nicht gelöscht werden.");
        }

        // Schritt 2: Kein Löschen, wenn es Buchungen gibt (auch alte oder stornierte).
        List<Buchung> buchungen = buchungRepository.findByZimmer(zimmer);
        if (!buchungen.isEmpty()) {
            throw new IllegalArgumentException("Zimmer " + zimmerNr + " hat Buchungen und kann nicht gelöscht werden. "
                    + "Bitte das Zimmer stattdessen sperren.");
        }

        // Schritt 3: Löschen. Hängen noch andere Daten daran (z. B. Defektmeldungen),
        // meldet die Datenbank eine DataIntegrityViolationException. Daraus wird eine verständliche Meldung.
        try {
            zimmerRepository.delete(zimmer);
        } catch (DataIntegrityViolationException fehler) {
            throw new IllegalArgumentException("Zimmer " + zimmerNr + " kann nicht gelöscht werden, "
                    + "weil noch andere Daten (z. B. Defektmeldungen) daran hängen.");
        }
    }

    // Lädt ein Zimmer über seine Nummer.
    // Wirft eine IllegalArgumentException, wenn es das Zimmer nicht (mehr) gibt.
    private Zimmer ladeZimmer(int zimmerNr) {
        // findById liefert eine Optional-Hülle; orElse(null) packt sie aus (null, wenn es nichts gibt).
        Zimmer zimmer = zimmerRepository.findById(zimmerNr).orElse(null);
        if (zimmer == null) {
            throw new IllegalArgumentException("Das Zimmer " + zimmerNr + " gibt es nicht mehr.");
        }
        return zimmer;
    }
}
