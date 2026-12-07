package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Fachregeln für den Check-in. Gehört zu UC22 FühreCheckInDurch.
// Ablauf: View → CheckinService → Repositories → Datenbank.
//
// Was beim Check-in passiert:
//   Buchung "gebucht" → "eingecheckt"   (Buchung.einchecken(), neu in UC22)
//   Zimmer  "nicht belegt" → "belegt"   (Zimmer.einchecken(), von Giuli / Zimmerstatus)
// Beides geschieht zusammen in einer Transaktion: entweder beides oder nichts.
//
// "heute" wird als Parameter übergeben statt LocalDate.now() zu benutzen.
// So können die Tests jeden beliebigen Tag durchspielen.
@Service
public class CheckinService {

    private final CheckinRepository checkinRepository;
    private final ZimmerRepository zimmerRepository;

    // Freie Zimmer für Ersatzzimmer (UC04 PrüfeVerfügbarkeit von Lukas).
    private final VerfuegbarkeitService verfuegbarkeitService;

    // Konstruktor: Spring übergibt alles automatisch.
    public CheckinService(CheckinRepository checkinRepository, ZimmerRepository zimmerRepository,
                          VerfuegbarkeitService verfuegbarkeitService) {
        this.checkinRepository = checkinRepository;
        this.zimmerRepository = zimmerRepository;
        this.verfuegbarkeitService = verfuegbarkeitService;
    }

    // Liste der Gäste, die eingecheckt werden können (UC22, Schritt 2).
    // Das sind Buchungen mit Status "gebucht", die heute anreisen ODER schon früher hätten
    // anreisen sollen (verspätete Gäste), deren Abreise aber noch nicht erreicht ist.
    // Bekommt: das heutige Datum.
    // Gibt zurück: die Buchungen, früheste Anreise zuerst (leer, wenn niemand anreist).
    public List<Buchung> ladeAnreisen(LocalDate heute) {
        return checkinRepository.findByStatusAndAnreiseLessThanEqualAndAbreiseAfterOrderByAnreiseAsc(
                Buchungsstatus.GEBUCHT, heute, heute);
    }

    // Vorschau: Gäste, die in den nächsten Tagen anreisen (nur zur Info, noch kein Check-in möglich).
    // Bekommt: das heutige Datum und wie viele Tage voraus (z. B. 2 = morgen und übermorgen).
    // Gibt zurück: die gebuchten Buchungen mit Anreise in diesem Zeitraum, früheste zuerst.
    public List<Buchung> ladeKommendeAnreisen(LocalDate heute, int tage) {
        return checkinRepository.findByStatusAndAnreiseBetweenOrderByAnreiseAsc(
                Buchungsstatus.GEBUCHT, heute.plusDays(1), heute.plusDays(tage));
    }

    // Lädt eine Buchung mit ihrem aktuellen Stand, z. B. für den Bestätigungsdialog (Schritt 3).
    // Bekommt: die Buchungsnummer. Gibt zurück: die Buchung.
    // Wirft eine IllegalArgumentException, wenn es die Buchung nicht gibt.
    public Buchung ladeBuchung(int buchungsNr) {
        Optional<Buchung> buchung = checkinRepository.findById(buchungsNr);
        if (buchung.isEmpty()) {
            throw new IllegalArgumentException("Es gibt keine Buchung mit der Nummer " + buchungsNr + ".");
        }
        return buchung.get();
    }

    // Kann ein Gast sofort in dieses Zimmer (UC22, Schritt 4)?
    // Bezugsfertig heißt: gereinigt, nicht gesperrt und nicht schon belegt.
    // Bekommt: das Zimmer. Gibt zurück: true oder false.
    public boolean istBezugsfertig(Zimmer zimmer) {
        return zimmer.getReinigungsstatus() == Reinigungsstatus.GEREINIGT
                && !zimmer.istGesperrt()
                && !zimmer.istBelegt();
    }

    // Warum ist ein Zimmer nicht bezugsfertig? Text für die Meldung an den Mitarbeiter (UC22 E1).
    // Bekommt: das Zimmer. Gibt zurück: z. B. "noch nicht gereinigt" (oder "" wenn es bezugsfertig ist).
    public String grundNichtBezugsfertig(Zimmer zimmer) {
        if (zimmer.istGesperrt()) {
            return "gesperrt (" + zimmer.getSperrgrund() + ")";
        }
        if (zimmer.istBelegt()) {
            return "bereits belegt";
        }
        if (zimmer.getReinigungsstatus() != Reinigungsstatus.GEREINIGT) {
            return "noch nicht gereinigt";
        }
        return "";
    }

    // Sucht Ersatzzimmer, wenn das gebuchte Zimmer nicht bezugsfertig ist (UC22 E1, Schritt 5).
    // Angeboten werden Zimmer mit derselben Klasse UND derselben Belegungsart (der Preis bleibt gleich),
    // die für den restlichen Aufenthalt frei und sofort bezugsfertig sind.
    // Bekommt: die Buchungsnummer und das heutige Datum.
    // Gibt zurück: die möglichen Ersatzzimmer (leer, wenn es keins gibt).
    public List<Zimmer> findeErsatzzimmer(int buchungsNr, LocalDate heute) {
        Buchung buchung = ladeBuchung(buchungsNr);
        Zimmer gebucht = buchung.getZimmer();

        // Frei im Zeitraum ab heute bis zur Abreise (Prüfung von Lukas, UC04).
        List<Zimmer> frei = verfuegbarkeitService.findeFreieZimmer(
                heute, buchung.getAbreise(), gebucht.getBelegungsart(), gebucht.getZimmerklasse());

        // Nur Zimmer behalten, die sofort bezogen werden können, und nicht das gebuchte selbst.
        // Bezugsfertig zusätzlich prüfen, weil ein Zimmer auch ohne Buchung als "belegt" markiert sein kann.
        List<Zimmer> ersatz = new ArrayList<>();
        for (Zimmer zimmer : frei) {
            if (zimmer.getZimmerNr() != gebucht.getZimmerNr() && istBezugsfertig(zimmer)) {
                ersatz.add(zimmer);
            }
        }
        return ersatz;
    }

    // Checkt den Gast ein (UC22, Schritt 5 bzw. E1 Schritt 7).
    // Bekommt:
    //   buchungsNr    – die Buchung
    //   ersatzzimmer  – null = gebuchtes Zimmer, sonst das gewählte Ersatzzimmer (E1)
    //   heute         – das heutige Datum
    // Gibt zurück: die eingecheckte Buchung (mit dem Zimmer, in das der Gast einzieht).
    // Wirft eine IllegalStateException oder IllegalArgumentException mit Meldung, wenn
    //   - die Buchung nicht "gebucht" ist,
    //   - die Anreise noch in der Zukunft oder der Aufenthalt schon vorbei ist,
    //   - das Ersatzzimmer nicht passt (andere Kategorie, nicht frei),
    //   - das Zimmer nicht bezugsfertig ist (prüft Zimmer.einchecken()).
    // Bei einem Fehler wird nichts gespeichert.
    @Transactional
    public Buchung einchecken(int buchungsNr, Zimmer ersatzzimmer, LocalDate heute) {
        // Schritt 1: Buchung frisch laden und Vorbedingungen prüfen.
        Buchung buchung = ladeBuchung(buchungsNr);
        if (buchung.getStatus() != Buchungsstatus.GEBUCHT) {
            throw new IllegalStateException("Buchung " + buchungsNr + " hat den Status \""
                    + buchung.getStatus().getBezeichnung() + "\" und kann nicht eingecheckt werden.");
        }
        if (buchung.getAnreise().isAfter(heute)) {
            throw new IllegalStateException("Buchung " + buchungsNr + " beginnt erst am "
                    + buchung.getAnreise() + ". Ein Check-in ist erst am Anreisetag möglich.");
        }
        if (!buchung.getAbreise().isAfter(heute)) {
            throw new IllegalStateException("Der Aufenthalt von Buchung " + buchungsNr + " ist bereits vorbei.");
        }

        // Schritt 2 (nur E1): Ersatzzimmer prüfen und der Buchung zuordnen.
        if (ersatzzimmer != null) {
            Zimmer ersatz = pruefeErsatzzimmer(buchung, ersatzzimmer, heute);
            buchung.setZimmer(ersatz);
        }

        // Schritt 3: Zimmer belegen. Zimmer.einchecken() prüft selbst noch einmal:
        // gereinigt, nicht gesperrt, nicht belegt. Sonst kommt eine Meldung und nichts wird gespeichert.
        Zimmer zimmer = buchung.getZimmer();
        zimmer.einchecken();

        // Schritt 4: Buchung auf "eingecheckt" setzen und beides speichern.
        buchung.einchecken();
        zimmerRepository.save(zimmer);
        return checkinRepository.save(buchung);
    }

    // ---------- Hilfsmethoden ----------

    // Prüft, ob das gewählte Ersatzzimmer erlaubt ist (UC22 E1).
    // Das Zimmer wird neu geladen, weil es in der Oberfläche veraltet sein kann.
    // Bekommt: die Buchung, das gewählte Zimmer und heute. Gibt zurück: das aktuelle Zimmer.
    private Zimmer pruefeErsatzzimmer(Buchung buchung, Zimmer gewaehlt, LocalDate heute) {
        Optional<Zimmer> geladen = zimmerRepository.findById(gewaehlt.getZimmerNr());
        if (geladen.isEmpty()) {
            throw new IllegalArgumentException("Zimmer " + gewaehlt.getZimmerNr() + " gibt es nicht.");
        }
        Zimmer ersatz = geladen.get();
        Zimmer gebucht = buchung.getZimmer();

        // Gleiche Kategorie, damit der gebuchte Preis weiter passt.
        if (ersatz.getZimmerklasse() != gebucht.getZimmerklasse()
                || ersatz.getBelegungsart() != gebucht.getBelegungsart()) {
            throw new IllegalArgumentException("Das Ersatzzimmer muss dieselbe Klasse und Belegungsart haben wie das gebuchte Zimmer.");
        }
        // Für den restlichen Aufenthalt frei? (zwischen Anzeige und Klick könnte es vergeben worden sein)
        if (!verfuegbarkeitService.istFrei(ersatz, heute, buchung.getAbreise())) {
            throw new IllegalStateException("Zimmer " + ersatz.getZimmerNr() + " ist inzwischen nicht mehr frei.");
        }
        return ersatz;
    }
}
