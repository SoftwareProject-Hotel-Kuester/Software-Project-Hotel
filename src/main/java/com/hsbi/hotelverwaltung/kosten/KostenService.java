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
// Die Statistik (UC31) liest sie über gespeicherteKostenposten(...).
// Eine Nacht heißt wie ihr Datum: 01.11. bis 30.11. sind 30 Nächte, beide Tage zählen mit.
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

    // Berechnet die Kosten für einen Zeitraum, OHNE zu speichern (UC33, Schritt 3). Geht beliebig oft.
    // Gibt einen Kostenposten pro Zimmerklasse zurück (noch nicht in der Datenbank).
    // Wirft eine IllegalArgumentException, wenn der Zeitraum ungültig ist oder ein Kostensatz fehlt.
    public List<Kostenposten> kostenBerechnen(LocalDate von, LocalDate bis) {
        // Schritt 1: Zeitraum prüfen.
        pruefeZeitraum(von, bis);

        // Schritt 2: Buchungen im Zeitraum holen. Die Abfrage zählt das Ende nicht mit, deshalb + 1 Tag.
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

    // Berechnet und speichert die Kosten für die Statistik (UC33, Schritte 4 und 5).
    // Wirft eine IllegalArgumentException wie oben oder wenn der Zeitraum schon gespeichert ist (UC33, E1).
    // @Transactional: Entweder werden alle Kostenposten gespeichert oder keiner.
    @Transactional
    public List<Kostenposten> kostenSpeichern(LocalDate von, LocalDate bis) {
        // Schritt 1: Zeitraum prüfen, damit der Datumsvergleich unten nicht an null scheitert.
        pruefeZeitraum(von, bis);

        // Schritt 2: Jede Nacht nur einmal speichern, sonst zählt die Statistik doppelt (UC33, E1).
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

    // Für die Statistik (UC31): alle gespeicherten Kostenposten, die ganz im Zeitraum liegen.
    // Gespeicherte Zeiträume überschneiden sich nie (E1), die Beträge darf man also addieren.
    public List<Kostenposten> gespeicherteKostenposten(LocalDate von, LocalDate bis) {
        return kostenpostenRepository.findByZeitraumVonGreaterThanEqualAndZeitraumBisLessThanEqual(von, bis);
    }

    // Berechnet den Kostenposten einer Zimmerklasse, oder null, wenn es von der Klasse keine Zimmer gibt.
    private Kostenposten kostenFuerKlasse(Zimmerklasse klasse, LocalDate von, LocalDate bis,
                                          List<Buchung> buchungen) {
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

    // Zählt die Zimmer einer Klasse. Gesperrte zählen mit, sie kosten trotzdem (z. B. Heizung).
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
    private int zaehleBelegteNaechte(Zimmerklasse klasse, LocalDate von, LocalDate bis,
                                     List<Buchung> buchungen) {
        int summe = 0;
        for (Buchung buchung : buchungen) {
            if (buchung.getZimmer().getZimmerklasse() == klasse) {
                summe = summe + naechteDerBuchungImZeitraum(buchung, von, bis);
            }
        }
        return summe;
    }

    // Zählt die Nächte einer Buchung im Zeitraum. Beispiel: Buchung 28.10.–03.11., Zeitraum November → 2 Nächte.
    private int naechteDerBuchungImZeitraum(Buchung buchung, LocalDate von, LocalDate bis) {
        // Die letzte Nacht einer Buchung ist der Tag vor der Abreise.
        LocalDate ersteNacht = buchung.getAnreise();
        LocalDate letzteNacht = buchung.getAbreise().minusDays(1);

        // Auf den Zeitraum zuschneiden.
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

    // Nächte von "von" bis "bis", beide mitgezählt. ChronoUnit.DAYS.between zählt nur die Abstände, deshalb + 1.
    private int naechteImZeitraum(LocalDate von, LocalDate bis) {
        return (int) ChronoUnit.DAYS.between(von, bis) + 1;
    }

    // Wirft eine IllegalArgumentException, wenn ein Datum fehlt oder "bis" vor "von" liegt.
    private void pruefeZeitraum(LocalDate von, LocalDate bis) {
        if (von == null || bis == null) {
            throw new IllegalArgumentException("Bitte einen Zeitraum auswählen.");
        }
        if (bis.isBefore(von)) {
            throw new IllegalArgumentException("Das Ende des Zeitraums darf nicht vor dem Anfang liegen.");
        }
    }

    // Kostenposten des zuletzt erfassten Zeitraums für die Tabelle (nur einer, damit die Summe stimmt).
    // Reihenfolge Economy, Standard, Premium; leer, wenn noch nichts erfasst ist.
    public List<Kostenposten> kostenpostenDesLetztenZeitraums() {
        List<Kostenposten> ergebnis = new ArrayList<>();
        List<Kostenposten> alle = kostenpostenRepository.findAllByOrderByKostenNrDesc();
        if (alle.isEmpty()) {
            return ergebnis;
        }

        // Der neueste Posten bestimmt den Zeitraum.
        Kostenposten neuester = alle.get(0);
        for (Kostenposten posten : alle) {
            if (posten.getZeitraumVon().equals(neuester.getZeitraumVon())
                    && posten.getZeitraumBis().equals(neuester.getZeitraumBis())) {
                // Vorne einfügen, weil die Liste "neueste zuerst" kommt.
                ergebnis.add(0, posten);
            }
        }
        return ergebnis;
    }
}
