package com.hsbi.hotelverwaltung.preis;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Fachregeln rund um Preise. Gehört zu UC03 PflegePreise und UC05 BerechnePreis.
// @Service: Spring erzeugt genau ein Objekt dieser Klasse und gibt es jeder Klasse, die es braucht.
@Service
public class PreisService {

    private final PreisRepository preisRepository;

    // Spring übergibt das Repository automatisch.
    public PreisService(PreisRepository preisRepository) {
        this.preisRepository = preisRepository;
    }

    // Sucht den Preis, der an einem Tag für Klasse und Belegungsart gilt (UC03 Schritt 4, UC05 Schritt 2).
    // Gibt den Preis zurück oder null, wenn an diesem Tag keiner gilt.
    public Preis preisAmTag(Zimmerklasse zimmerklasse, Belegungsart belegungsart, LocalDate datum) {
        List<Preis> preise = preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(
                zimmerklasse, belegungsart);

        // Preise überschneiden sich nie (dafür sorgt UC03), also gilt höchstens einer.
        for (Preis preis : preise) {
            if (preis.giltAm(datum)) {
                return preis;
            }
        }
        return null;
    }

    // Legt einen neuen Preis an (UC03, Schritte 4 bis 7) und gibt ihn zurück.
    // Wirft eine IllegalArgumentException bei ungültigen Eingaben oder wenn schon ein Preis
    // am selben Tag oder später beginnt.
    // @Transactional: Beide Speichervorgänge (alten Preis beenden, neuen speichern) klappen zusammen oder gar nicht.
    @Transactional
    public Preis preisAnlegen(Zimmerklasse zimmerklasse, Belegungsart belegungsart,
                              BigDecimal nachtpreis, LocalDate gueltigAb) {
        // Schritt 1: Eingaben und Starttag prüfen.
        pruefeEingaben(zimmerklasse, belegungsart, nachtpreis, gueltigAb);
        pruefeNeuenStart(zimmerklasse, belegungsart, gueltigAb);

        // Schritt 2: Ein alter Preis endet am Vortag, damit an jedem Tag genau ein Preis gilt (UC03, E1).
        Preis alterPreis = preisAmTag(zimmerklasse, belegungsart, gueltigAb);
        if (alterPreis != null) {
            alterPreis.beenden(gueltigAb.minusDays(1));
            preisRepository.save(alterPreis);
        }

        // Schritt 3: Neuen Preis speichern. Bestehende Buchungen behalten ihren eigenen Preis.
        Preis neuerPreis = new Preis(zimmerklasse, belegungsart, nachtpreis, gueltigAb);
        return preisRepository.save(neuerPreis);
    }

    // Prüft, ob ein neuer Preis an diesem Tag beginnen darf (UC03, Schritt 4).
    // Beginnt schon ein Preis am selben Tag oder später, wird abgelehnt: Der alte Preis müsste sonst
    // vor seinem eigenen Start enden. Die Seite ruft das schon vor der Rückfrage auf.
    // Wirft eine IllegalArgumentException, wenn der Starttag nicht erlaubt ist.
    public void pruefeNeuenStart(Zimmerklasse zimmerklasse, Belegungsart belegungsart, LocalDate gueltigAb) {
        List<Preis> preise = preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(
                zimmerklasse, belegungsart);

        for (Preis preis : preise) {
            if (!preis.getGueltigAb().isBefore(gueltigAb)) {
                throw new IllegalArgumentException("Es gibt schon einen Preis ab "
                        + preis.getGueltigAb().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        + ". Der neue Preis muss nach diesem Tag beginnen.");
            }
        }
    }

    // Berechnet den Gesamtpreis eines Aufenthalts (UC05). Jede Nacht kostet den Preis, der an diesem Tag gilt.
    // Genutzt von UC08, UC09, UC16 und UC17.
    // Wirft eine IllegalArgumentException, wenn die Abreise nicht nach der Anreise liegt
    // oder für eine Nacht kein Preis hinterlegt ist (UC05, E2).
    public BigDecimal berechnePreis(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        // Schritt 1: Ohne mindestens eine Nacht gibt es nichts zu berechnen.
        if (anreise == null || abreise == null || !abreise.isAfter(anreise)) {
            throw new IllegalArgumentException("Die Abreise muss nach der Anreise liegen.");
        }

        // Schritt 2: Jede Nacht einzeln durchgehen. Der Abreisetag selbst ist keine Nacht mehr.
        BigDecimal gesamtpreis = BigDecimal.ZERO;
        LocalDate nacht = anreise;
        while (nacht.isBefore(abreise)) {
            Preis preis = preisAmTag(zimmer.getZimmerklasse(), zimmer.getBelegungsart(), nacht);

            // UC05, E2: Ohne Preis darf nicht gebucht werden, die Hotelleitung muss ihn erst pflegen.
            if (preis == null) {
                throw new IllegalArgumentException("Für " + zimmer.getZimmerklasse().getBezeichnung() + " / "
                        + zimmer.getBelegungsart().getBezeichnung() + " ist am "
                        + nacht.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        + " kein Preis hinterlegt. Bitte die Hotelleitung informieren.");
            }

            // BigDecimal ist unveränderlich: add gibt eine neue Zahl zurück.
            gesamtpreis = gesamtpreis.add(preis.getNachtpreis());
            nacht = nacht.plusDays(1);
        }

        // Schritt 3: Gesamtpreis zurückgeben. Gespeichert wird er erst mit der Buchung.
        return gesamtpreis;
    }

    // Gibt den Preis zurück, der direkt nach diesem Preis gilt (Spalte "Folgepreis"),
    // oder null, wenn der Preis unbegrenzt gilt.
    public Preis folgePreis(Preis preis) {
        if (preis.getGueltigBis() == null) {
            return null;
        }
        LocalDate ersterTagDanach = preis.getGueltigBis().plusDays(1);
        return preisAmTag(preis.getZimmerklasse(), preis.getBelegungsart(), ersterTagDanach);
    }

    // Lädt alle Preise für die Preisliste (UC03, Schritt 2).
    // Sortiert nach Klasse (Economy, Standard, Premium), dann Belegungsart, dann Startdatum.
    public List<Preis> allePreise() {
        List<Preis> allePreise = new ArrayList<>();

        // values() liefert die Reihenfolge aus dem Enum. Die Datenbank würde alphabetisch sortieren.
        for (Zimmerklasse zimmerklasse : Zimmerklasse.values()) {
            for (Belegungsart belegungsart : Belegungsart.values()) {
                allePreise.addAll(preisRepository.findByZimmerklasseAndBelegungsartOrderByGueltigAbAsc(
                        zimmerklasse, belegungsart));
            }
        }
        return allePreise;
    }

    // Prüft die Eingaben für einen neuen Preis (UC03, Schritt 3).
    // Wirft eine IllegalArgumentException, wenn eine Eingabe fehlt oder ungültig ist.
    private void pruefeEingaben(Zimmerklasse zimmerklasse, Belegungsart belegungsart,
                                BigDecimal nachtpreis, LocalDate gueltigAb) {
        if (zimmerklasse == null) {
            throw new IllegalArgumentException("Bitte eine Zimmerklasse auswählen.");
        }
        if (belegungsart == null) {
            throw new IllegalArgumentException("Bitte eine Belegungsart auswählen.");
        }
        // Ein Preis von 0 € oder weniger ergibt keinen Sinn. compareTo <= 0 heißt "kleiner oder gleich 0".
        if (nachtpreis == null || nachtpreis.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Der Nachtpreis muss größer als 0 sein.");
        }
        if (gueltigAb == null) {
            throw new IllegalArgumentException("Bitte angeben, ab wann der Preis gilt.");
        }
    }
}
