package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Berechnet die Kosten für einen Zeitraum und speichert sie auf Wunsch. Gehört zu UC33 ErfasseKosten.
// Die gespeicherten Kosten liest später die Statistik (UC31) über gespeicherteKostenposten(...).
// Ablauf: KostenView → KostenService → Repositories → Datenbank.
//
// Eine "Nacht" wird wie in UC05 nach ihrem Datum benannt.
// Der Zeitraum 01.11. bis 30.11. hat also 30 Nächte, beide Tage zählen mit.
@Service
public class KostenService {

    // Diese Buchungen belegen ein Zimmer. Stornierte zählen nicht, das Zimmer war ja frei.
    // AUSGECHECKT zählt, weil Kosten meist für vergangene Zeiträume erfasst werden.
    private static final List<Buchungsstatus> BELEGENDE_STATUS =
            List.of(Buchungsstatus.GEBUCHT, Buchungsstatus.EINGECHECKT, Buchungsstatus.AUSGECHECKT);

    private final KostensatzRepository kostensatzRepository;
    private final KostenpostenRepository kostenpostenRepository;
    private final ZimmerRepository zimmerRepository;
    private final BuchungRepository buchungRepository;

    // Spring übergibt alle Repositories automatisch.
    public KostenService(KostensatzRepository kostensatzRepository,
                         KostenpostenRepository kostenpostenRepository,
                         ZimmerRepository zimmerRepository,
                         BuchungRepository buchungRepository) {
        this.kostensatzRepository = kostensatzRepository;
        this.kostenpostenRepository = kostenpostenRepository;
        this.zimmerRepository = zimmerRepository;
        this.buchungRepository = buchungRepository;
    }

    // Berechnet die Kosten für einen Zeitraum, OHNE zu speichern (UC33, Schritt 3).
    // Geht beliebig oft und für jeden Zeitraum, z. B. "Was hat diese eine Woche gekostet?".
    // Bekommt: erste und letzte Nacht des Zeitraums.
    // Gibt zurück: einen Kostenposten pro Zimmerklasse (noch nicht in der Datenbank).
    // Wirft eine IllegalArgumentException, wenn der Zeitraum ungültig ist oder ein Kostensatz fehlt.
    public List<Kostenposten> kostenBerechnen(LocalDate von, LocalDate bis) {
        // Schritt 1: Zeitraum prüfen.
        pruefeZeitraum(von, bis);

        // Schritt 2: Alle Buchungen holen, die in den Zeitraum fallen.
        // Die Abfrage erwartet ein Ende, das nicht mehr mitzählt, deshalb bis + 1 Tag.
        List<Buchung> buchungen = buchungRepository.findUeberschneidende(von, bis.plusDays(1), BELEGENDE_STATUS);

        // Schritt 3: Für jede Zimmerklasse die Kosten berechnen.
        List<Kostenposten> ergebnis = new ArrayList<>();
        for (Zimmerklasse klasse : Zimmerklasse.values()) {
            Kostenposten posten = kostenFuerKlasse(klasse, von, bis, buchungen);
            if (posten != null) {
                ergebnis.add(posten);
            }
        }
        return ergebnis;
    }

    // Berechnet die Kosten für einen Zeitraum und speichert sie für die Statistik (UC33, Schritte 4 und 5).
    // Bekommt: erste und letzte Nacht des Zeitraums.
    // Gibt zurück: die gespeicherten Kostenposten.
    // Wirft eine IllegalArgumentException, wenn der Zeitraum ungültig ist, ein Kostensatz fehlt
    // oder der Zeitraum schon ganz oder teilweise gespeichert ist (UC33, E1).
    //
    // @Transactional: Entweder werden alle Kostenposten gespeichert oder keiner.
    @Transactional
    public List<Kostenposten> kostenSpeichern(LocalDate von, LocalDate bis) {
        // Schritt 1: Zeitraum prüfen, damit der Datumsvergleich unten nicht an null scheitert.
        pruefeZeitraum(von, bis);

        // Schritt 2: Jede Nacht darf nur einmal gespeichert sein (UC33, E1).
        // Sonst zählt die Statistik (UC31) die Kosten dieser Nächte doppelt.
        if (kostenpostenRepository.existsByZeitraumVonLessThanEqualAndZeitraumBisGreaterThanEqual(bis, von)) {
            throw new IllegalArgumentException("Für diesen Zeitraum sind schon Kosten gespeichert "
                    + "(ganz oder teilweise). Berechnen geht weiterhin, Speichern nicht.");
        }

        // Schritt 3: Berechnen wie oben und jeden Posten speichern.
        List<Kostenposten> gespeichert = new ArrayList<>();
        for (Kostenposten posten : kostenBerechnen(von, bis)) {
            gespeichert.add(kostenpostenRepository.save(posten));
        }
        return gespeichert;
    }

    // Für die Statistik (UC31, Gruppe 2): alle gespeicherten Kostenposten, die ganz im Zeitraum liegen.
    // Weil sich gespeicherte Zeiträume nie überschneiden (E1), darf man die Beträge einfach addieren.
    // Bekommt: Anfang und Ende des Auswertungszeitraums.
    // Gibt zurück: die passenden Kostenposten (leer, wenn für den Zeitraum nichts gespeichert ist).
    public List<Kostenposten> gespeicherteKostenposten(LocalDate von, LocalDate bis) {
        return kostenpostenRepository.findByZeitraumVonGreaterThanEqualAndZeitraumBisLessThanEqual(von, bis);
    }

    // Berechnet den Kostenposten für eine einzelne Zimmerklasse.
    // Bekommt: die Klasse, den Zeitraum und alle Buchungen im Zeitraum.
    // Gibt zurück: den berechneten (noch nicht gespeicherten) Kostenposten,
    // oder null, wenn es von dieser Klasse keine Zimmer gibt.
    private Kostenposten kostenFuerKlasse(Zimmerklasse klasse, LocalDate von, LocalDate bis,
                                          List<Buchung> buchungen) {
        // Ohne Zimmer dieser Klasse entstehen auch keine Kosten.
        int anzahlZimmer = zaehleZimmer(klasse);
        if (anzahlZimmer == 0) {
            return null;
        }

        // Vorbedingung von UC33: Der Kostensatz muss gepflegt sein, sonst kann nicht gerechnet werden.
        Kostensatz satz = kostensatzRepository.findById(klasse).orElse(null);
        if (satz == null) {
            throw new IllegalArgumentException("Für " + klasse.getBezeichnung()
                    + " ist kein Kostensatz hinterlegt.");
        }

        // Alle möglichen Nächte = Zimmer × Nächte. Was nicht belegt ist, ist unbelegt.
        int alleNaechte = anzahlZimmer * naechteImZeitraum(von, bis);
        int belegteNaechte = zaehleBelegteNaechte(klasse, von, bis, buchungen);
        int unbelegteNaechte = alleNaechte - belegteNaechte;

        Kostenposten posten = new Kostenposten(von, bis, klasse);
        posten.berechnen(belegteNaechte, unbelegteNaechte, satz);
        return posten;
    }

    // Zählt, wie viele Zimmer es von einer Klasse gibt.
    // Gesperrte Zimmer zählen mit, weil sie trotzdem Kosten verursachen (z. B. Heizung).
    // Bekommt: die Zimmerklasse. Gibt zurück: die Anzahl der Zimmer.
    private int zaehleZimmer(Zimmerklasse klasse) {
        int anzahl = 0;
        for (Zimmer zimmer : zimmerRepository.findAll()) {
            if (zimmer.getZimmerklasse() == klasse) {
                anzahl++;
            }
        }
        return anzahl;
    }

    // Zählt die belegten Nächte aller Zimmer einer Klasse im Zeitraum.
    // Bekommt: die Klasse, den Zeitraum und alle Buchungen im Zeitraum.
    // Gibt zurück: die Summe der belegten Nächte.
    private int zaehleBelegteNaechte(Zimmerklasse klasse, LocalDate von, LocalDate bis,
                                     List<Buchung> buchungen) {
        int summe = 0;
        for (Buchung buchung : buchungen) {
            // Nur Buchungen für Zimmer dieser Klasse zählen.
            if (buchung.getZimmer().getZimmerklasse() == klasse) {
                summe = summe + naechteDerBuchungImZeitraum(buchung, von, bis);
            }
        }
        return summe;
    }

    // Zählt, wie viele Nächte einer Buchung in den Zeitraum fallen.
    // Beispiel: Buchung 28.10. bis 03.11., Zeitraum November → nur 01.11. und 02.11. zählen (2 Nächte).
    // Bekommt: die Buchung und den Zeitraum. Gibt zurück: die Anzahl Nächte (0 oder mehr).
    private int naechteDerBuchungImZeitraum(Buchung buchung, LocalDate von, LocalDate bis) {
        // Die letzte Nacht einer Buchung ist der Tag vor der Abreise.
        LocalDate ersteNacht = buchung.getAnreise();
        LocalDate letzteNacht = buchung.getAbreise().minusDays(1);

        // Auf den Zeitraum zuschneiden: nicht vor "von" anfangen, nicht nach "bis" aufhören.
        if (ersteNacht.isBefore(von)) {
            ersteNacht = von;
        }
        if (letzteNacht.isAfter(bis)) {
            letzteNacht = bis;
        }

        // Liegt danach nichts mehr im Zeitraum, zählt die Buchung nicht.
        if (ersteNacht.isAfter(letzteNacht)) {
            return 0;
        }
        return naechteImZeitraum(ersteNacht, letzteNacht);
    }

    // Zählt die Nächte von "von" bis "bis", beide Tage zählen mit.
    // Beispiel: 01.11. bis 30.11. = 30 Nächte.
    // ChronoUnit.DAYS.between zählt die Tage dazwischen (29), deshalb + 1.
    private int naechteImZeitraum(LocalDate von, LocalDate bis) {
        return (int) ChronoUnit.DAYS.between(von, bis) + 1;
    }

    // Prüft, ob der Zeitraum gültig ist.
    // Wirft eine IllegalArgumentException, wenn ein Datum fehlt oder "bis" vor "von" liegt.
    private void pruefeZeitraum(LocalDate von, LocalDate bis) {
        if (von == null || bis == null) {
            throw new IllegalArgumentException("Bitte einen Zeitraum auswählen.");
        }
        if (bis.isBefore(von)) {
            throw new IllegalArgumentException("Das Ende des Zeitraums darf nicht vor dem Anfang liegen.");
        }
    }

    // Lädt die Kostenposten des zuletzt erfassten Zeitraums, für die Tabelle mit Gesamtsumme.
    // Nur ein Zeitraum, damit die Summe nicht mehrere Zeiträume vermischt.
    // Gibt zurück: die Posten in der Reihenfolge Economy, Standard, Premium (leer, wenn noch nichts erfasst ist).
    public List<Kostenposten> kostenpostenDesLetztenZeitraums() {
        List<Kostenposten> ergebnis = new ArrayList<>();
        List<Kostenposten> alle = kostenpostenRepository.findAllByOrderByKostenNrDesc();
        if (alle.isEmpty()) {
            return ergebnis;
        }

        // Der neueste Posten bestimmt den Zeitraum. Alle Posten mit demselben Zeitraum gehören dazu.
        Kostenposten neuester = alle.get(0);
        for (Kostenposten posten : alle) {
            if (posten.getZeitraumVon().equals(neuester.getZeitraumVon())
                    && posten.getZeitraumBis().equals(neuester.getZeitraumBis())) {
                // Vorne einfügen: Die Liste kommt "neueste zuerst", so wird daraus Economy, Standard, Premium.
                ergebnis.add(0, posten);
            }
        }
        return ergebnis;
    }
}
