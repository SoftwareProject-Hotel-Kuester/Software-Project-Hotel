// Ben und Leonard
package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Adresse;
import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.domain.Gast;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// Fachregeln rund um Gästeprofile.
// Gehört zu UC11 LegeGastprofilAn und UC12 BearbeiteGastprofil.
// Ablauf: View → GastService → GastprofilRepository → Datenbank.
// Die View spricht nie direkt mit der Datenbank.
//
// @Service: Spring erzeugt beim Start genau ein Objekt dieser Klasse
// und gibt es jeder Klasse, die es im Konstruktor verlangt.
@Service
public class GastService {

    // Steht im Feld "Land" nichts, nehmen wir Deutschland an.
    private static final String STANDARD_LAND = "Deutschland";

    // So lang darf ein Text in der Datenbank höchstens sein (Standardlänge einer Textspalte).
    private static final int MAX_LAENGE = 255;

    // Regeln für die Eingabefelder als reguläre Ausdrücke (Regex).
    // \p{L} = ein Buchstabe, auch mit Umlaut oder Akzent (ä, é, ł ...).
    // Name: beginnt mit einem Buchstaben, danach Buchstaben, Leerzeichen, Punkt, Apostroph oder Bindestrich.
    private static final String NAME = "\\p{L}[\\p{L} .'-]{0,49}";
    // Ort: wie ein Name, zusätzlich Klammern und Schrägstrich, z. B. "Halle (Westf.)".
    private static final String ORT = "\\p{L}[\\p{L} .'()/-]{0,59}";
    // Land: Buchstaben, Leerzeichen, Punkt und Bindestrich.
    private static final String LAND = "\\p{L}[\\p{L} .-]{0,49}";
    // Straße: Buchstaben und Ziffern, z. B. "Straße des 17. Juni". Mindestens zwei Buchstaben prüfen wir extra.
    private static final String STRASSE = "[\\p{L}0-9][\\p{L}0-9 .'/-]{1,99}";
    // Hausnummer: Ziffern, danach evtl. ein Buchstabe, auch als Bereich: "12", "5a", "12 b", "12-14".
    private static final String HAUSNUMMER = "[0-9]{1,5} ?[a-zA-Z]?( ?[-/] ?[0-9]{1,5} ?[a-zA-Z]?)?";
    // PLZ in Deutschland: genau fünf Ziffern.
    private static final String PLZ_DEUTSCHLAND = "[0-9]{5}";
    // PLZ im Ausland: Ziffern und Buchstaben, z. B. "6020" (Österreich) oder "1012 AB" (Niederlande).
    private static final String PLZ_AUSLAND = "[0-9A-Za-z][0-9A-Za-z -]{1,9}";
    // Telefon: Ziffern mit Leerzeichen, +, /, Klammern oder Bindestrich, z. B. "+49 521 123456".
    private static final String TELEFON = "\\+?[0-9 /()-]+";

    // Über das Repository lesen und speichern wir Gäste in der Datenbank.
    private final GastprofilRepository gastprofilRepository;

    // Über dieses Repository sehen wir ALLE Benutzer (Gäste und Mitarbeiter).
    // Das brauchen wir für die E-Mail-Prüfung: Die E-Mail ist in der Tabelle "benutzer"
    // eindeutig, sie darf also auch nicht einem Mitarbeiter gehören.
    private final BenutzerRepository benutzerRepository;

    // Änderungsprotokoll: wer hat wann einen Gast angelegt oder bearbeitet (Liste "Zuletzt geändert").
    private final GastaenderungRepository gastaenderungRepository;

    // Konstruktor: Spring übergibt beide Repositories automatisch, weil sie hier als Parameter stehen.
    // Bekommt: das GastprofilRepository und das BenutzerRepository. Gibt nichts zurück.
    public GastService(GastprofilRepository gastprofilRepository, BenutzerRepository benutzerRepository,
                       GastaenderungRepository gastaenderungRepository) {
        this.gastprofilRepository = gastprofilRepository;
        this.benutzerRepository = benutzerRepository;
        this.gastaenderungRepository = gastaenderungRepository;
    }

    // Legt ein neues Gästeprofil an und speichert es in der Datenbank (UC11).
    // Bekommt: die Eingaben aus der Maske und ob der Mitarbeiter trotz Dublette anlegen will.
    //          trotzDublette = true, wenn er im Dialog "Trotzdem neu anlegen" gewählt hat (E1).
    // Gibt zurück: den gespeicherten Gast. Seine Gastnummer ist danach vergeben.
    // Wirft eine IllegalArgumentException, wenn eine Eingabe ungültig ist (E2),
    // die E-Mail schon vergeben ist oder es eine Dublette gibt und trotzDublette = false ist (E1).
    //
    // @Transactional: Gast und Adresse werden zusammen gespeichert oder gar nicht.
    @Transactional
    public Gast gastprofilAnlegen(GastDaten daten, boolean trotzDublette) {
        // Schritt 2: Eingaben prüfen.
        // Wir prüfen hier noch einmal, auch wenn die View das schon getan hat.
        // So kann auch eine fehlerhafte View keine ungültigen Daten speichern.
        pruefeEingaben(daten);

        // Schritt 3: Gibt es die E-Mail schon, darf NIE ein zweites Profil entstehen.
        // Die E-Mail ist zugleich der Anmeldename und in der Datenbank eindeutig.
        pruefe(!emailIstVergeben(daten.email()), "Die E-Mail-Adresse " + bereinigeEmail(daten.email()) + " ist bereits vergeben.");

        // Schritt 3: Gleicher Name und Geburtsdatum → nur anlegen, wenn der Mitarbeiter es so will (E1).
        pruefe(trotzDublette || findeDubletten(daten).isEmpty(), "Es gibt bereits einen Gast mit diesem Namen und Geburtsdatum.");

        // Schritt 4: Gast erzeugen. Der Konstruktor braucht E-Mail, Vorname, Nachname, Geburtsdatum.
        Gast neuerGast = new Gast(
                bereinigeEmail(daten.email()),
                daten.vorname().trim(),
                daten.nachname().trim(),
                daten.geburtsdatum());

        // Optionale Angaben: Leere Felder speichern wir als null, nicht als "".
        neuerGast.setTelefon(leerWirdNull(daten.telefon()));
        neuerGast.setPraeferenzen(leerWirdNull(daten.praeferenzen()));

        // Ein Mitarbeiter legt das Profil an, der Gast hat also kein Konto im Gästeportal
        // und kein Passwort. Er kann sich deshalb nicht selbst anmelden.
        neuerGast.setHatKonto(false);

        // Die Anschrift ist eine eigene Tabelle. Sie wird mit dem Gast zusammen gespeichert.
        neuerGast.setAdresse(erstelleAdresse(daten));

        // Gast in der Datenbank speichern und zurückgeben.
        // Erst beim Speichern vergibt die Datenbank die Gastnummer.
        Gast gespeichert = gastprofilRepository.save(neuerGast);
        protokollieren(gespeichert, Gastaenderung.Art.ANGELEGT);
        return gespeichert;
    }

    // Prüft, ob alle Eingaben für ein Gästeprofil gültig sind (UC11, Schritt 2).
    // Öffentlich, damit die View vor der Dublettensuche prüfen kann.
    // Bekommt: die Eingaben aus der Maske.
    // Gibt nichts zurück. Wirft eine IllegalArgumentException mit einer Meldung
    // für den Mitarbeiter, sobald die erste Eingabe ungültig ist (E2).
    public void pruefeEingaben(GastDaten daten) {
        // Name: Ohne Namen kann der Mitarbeiter den Gast später nicht wiederfinden.
        // Ziffern oder Sonderzeichen wie @ oder # gehören nicht in einen Namen.
        pruefePflichtfeld(daten.vorname(), "Bitte einen Vornamen eingeben.");
        pruefe(passt(daten.vorname(), NAME), "Der Vorname darf nur Buchstaben enthalten (auch Leerzeichen und Bindestrich).");
        pruefePflichtfeld(daten.nachname(), "Bitte einen Nachnamen eingeben.");
        pruefe(passt(daten.nachname(), NAME), "Der Nachname darf nur Buchstaben enthalten (auch Leerzeichen und Bindestrich).");

        // Geburtsdatum: Pflicht, weil wir damit gleichnamige Gäste unterscheiden.
        // Mehr als 120 Jahre zurück ist ein Tippfehler, z. B. 1095 statt 1995.
        pruefe(daten.geburtsdatum() != null, "Bitte ein Geburtsdatum eingeben.");
        pruefe(!daten.geburtsdatum().isAfter(LocalDate.now()), "Das Geburtsdatum darf nicht in der Zukunft liegen.");
        pruefe(daten.geburtsdatum().isAfter(LocalDate.now().minusYears(120)), "Bitte ein gültiges Geburtsdatum eingeben.");

        // E-Mail: Pflicht, weil sie in der Datenbank nicht leer sein darf.
        pruefePflichtfeld(daten.email(), "Bitte eine E-Mail-Adresse eingeben.");
        pruefe(istGueltigeEmail(daten.email()), "Bitte eine gültige E-Mail-Adresse eingeben, z. B. max@beispiel.de.");

        // Telefon ist freiwillig. Wenn etwas drinsteht, muss es wie eine Telefonnummer aussehen
        // (5 bis 15 Ziffern, erlaubt sind außerdem Leerzeichen, +, /, Klammern und Bindestrich).
        String telefon = leerWirdNull(daten.telefon());
        if (telefon != null) {
            pruefe(telefon.matches(TELEFON) && zwischen(anzahlZiffern(telefon), 5, 15),
                    "Bitte eine gültige Telefonnummer eingeben, z. B. 0521 123456.");
        }

        // Anschrift: Laut US04 gibt der Mitarbeiter die Anschrift ein.
        pruefePflichtfeld(daten.strasse(), "Bitte eine Straße eingeben.");
        pruefe(passt(daten.strasse(), STRASSE) && anzahlBuchstaben(daten.strasse()) >= 2,
                "Bitte eine gültige Straße eingeben, z. B. Hauptstraße.");
        pruefePflichtfeld(daten.hausnummer(), "Bitte eine Hausnummer eingeben.");
        pruefe(passt(daten.hausnummer(), HAUSNUMMER), "Bitte eine gültige Hausnummer eingeben, z. B. 12 oder 5a.");

        // Postleitzahl: In Deutschland genau fünf Ziffern. Im Ausland gibt es auch
        // Buchstaben, z. B. "1012 AB" in den Niederlanden. Eine Ziffer muss aber immer dabei sein.
        pruefePflichtfeld(daten.plz(), "Bitte eine Postleitzahl eingeben.");
        if (STANDARD_LAND.equalsIgnoreCase(landOderStandard(daten))) {
            pruefe(passt(daten.plz(), PLZ_DEUTSCHLAND), "Die Postleitzahl muss aus genau 5 Ziffern bestehen, z. B. 33602.");
        } else {
            pruefe(passt(daten.plz(), PLZ_AUSLAND) && anzahlZiffern(daten.plz()) > 0,
                    "Bitte eine gültige Postleitzahl eingeben.");
        }

        pruefePflichtfeld(daten.ort(), "Bitte einen Ort eingeben.");
        pruefe(passt(daten.ort(), ORT), "Der Ort darf nur Buchstaben enthalten, z. B. Bielefeld.");

        // Land ist freiwillig (leer = Deutschland). Wenn etwas drinsteht, nur Buchstaben.
        String land = leerWirdNull(daten.land());
        if (land != null) {
            pruefe(land.matches(LAND), "Das Land darf nur Buchstaben enthalten, z. B. Österreich.");
        }

        // Präferenzen sind Freitext. Mehr als 255 Zeichen passen nicht in die Datenbank.
        pruefe(daten.praeferenzen() == null || daten.praeferenzen().length() <= MAX_LAENGE,
                "Die Präferenzen dürfen höchstens " + MAX_LAENGE + " Zeichen lang sein.");
    }

    // Sucht Gäste, die vermutlich dieselbe Person sind (UC11, Schritt 3).
    // Eine Dublette ist ein Gast mit gleicher E-Mail-Adresse
    // oder mit gleichem Vornamen, Nachnamen und Geburtsdatum.
    // Bekommt: die Eingaben aus der Maske (vorher mit pruefeEingaben geprüft).
    // Gibt zurück: Liste der passenden Gäste, jeder nur einmal (leer = keine Dublette).
    public List<Gast> findeDubletten(GastDaten daten) {
        // Treffer 1: gleiche E-Mail-Adresse (steht vorne in der Liste).
        List<Gast> dubletten = new ArrayList<>();
        gastprofilRepository.findByEmailIgnoreCase(bereinigeEmail(daten.email())).ifPresent(dubletten::add);

        // Treffer 2: gleicher Name und gleiches Geburtsdatum.
        // Derselbe Gast kann bei beiden Suchen auftauchen. Dann nur einmal in die Liste.
        for (Gast gast : gastprofilRepository.findByVornameIgnoreCaseAndNachnameIgnoreCaseAndGeburtsdatum(
                daten.vorname().trim(), daten.nachname().trim(), daten.geburtsdatum())) {
            if (dubletten.stream().noneMatch(vorhandener -> vorhandener.istDerselbeWie(gast))) {
                dubletten.add(gast);
            }
        }
        return dubletten;
    }

    // Prüft, ob es schon einen Benutzer (Gast ODER Mitarbeiter) mit dieser E-Mail-Adresse gibt.
    // Bekommt: die E-Mail-Adresse (Groß-/Kleinschreibung und Leerzeichen egal).
    // Gibt zurück: true, wenn die E-Mail schon vergeben ist, sonst false.
    public boolean emailIstVergeben(String email) {
        return benutzerRepository.findByEmailIgnoreCase(bereinigeEmail(email)).isPresent();
    }

    // ---------- UC12 BearbeiteGastprofil ----------

    // Sucht Gäste für die Suchmaske (UC12, Schritt 3).
    // Der Mitarbeiter tippt EINEN Suchbegriff. Daran erkennen wir, wonach gesucht wird:
    //   - nur Ziffern, z. B. "7"            → Gastnummer
    //   - enthält ein @, z. B. "anna@web.de" → E-Mail-Adresse
    //   - sonst, z. B. "Anna Schmidt"        → Name (jedes Wort muss im Namen vorkommen)
    // Bekommt: den Suchbegriff.
    // Gibt zurück: Liste der passenden Gäste (leer, wenn es keine gibt).
    // Wirft eine IllegalArgumentException, wenn der Suchbegriff leer ist.
    public List<Gast> sucheGaeste(String suchbegriff) {
        pruefePflichtfeld(suchbegriff, "Bitte einen Namen, eine E-Mail-Adresse oder eine Gastnummer eingeben.");
        String begriff = suchbegriff.trim();

        // Fall 1: nur Ziffern → Gastnummer. Höchstens 9 Ziffern, sonst passt die Zahl nicht in ein int.
        // .stream().toList(): aus dem Optional (Gast oder nichts) wird eine Liste mit 1 oder 0 Gästen.
        if (begriff.matches("\\d{1,9}")) {
            return gastprofilRepository.findById(Integer.parseInt(begriff)).stream().toList();
        }

        // Fall 2: enthält ein @ → E-Mail-Adresse.
        if (begriff.contains("@")) {
            return gastprofilRepository.findByEmailIgnoreCase(bereinigeEmail(begriff)).stream().toList();
        }

        // Fall 3: Name. "Anna Schmidt" wird in die Wörter "anna" und "schmidt" zerlegt.
        // \\s+ heißt: an einem oder mehreren Leerzeichen trennen.
        String[] woerter = begriff.toLowerCase().split("\\s+");

        // Erst mit dem ersten Wort in der Datenbank suchen (Vor- oder Nachname enthält es) ...
        List<Gast> kandidaten = gastprofilRepository
                .findByVornameContainingIgnoreCaseOrNachnameContainingIgnoreCase(woerter[0], woerter[0]);

        // ... dann nur die behalten, in deren vollem Namen ALLE Wörter vorkommen
        // (z. B. "anna schmidt" enthält "anna" und "schm").
        return kandidaten.stream()
                .filter(gast -> Arrays.stream(woerter).allMatch(gast.getVollerName().toLowerCase()::contains))
                .toList();
    }

    // ---------- Änderungsprotokoll und Kennzahlen (Seite "Gästeprofil bearbeiten") ----------

    // Die zuletzt geänderten Gäste, neueste Änderung zuerst. Jeder Gast steht nur einmal drin,
    // und zwar mit seiner neuesten Änderung (angelegt oder bearbeitet).
    // Bekommt: wie viele Gäste höchstens. Gibt zurück: die Protokolleinträge.
    public List<Gastaenderung> zuletztGeaendert(int anzahl) {
        // Set.add gibt nur beim ersten Mal true zurück → spätere (ältere) Einträge desselben Gastes fallen raus.
        Set<Integer> schonDrin = new HashSet<>();
        return gastaenderungRepository.findTop50ByOrderByZeitpunktDescAenderungsNrDesc().stream()
                .filter(aenderung -> schonDrin.add(aenderung.getGast().getGastNr()))
                .limit(anzahl)
                .toList();
    }

    // Kennzahl "Gäste gesamt".
    public long anzahlGaeste() {
        return gastprofilRepository.count();
    }

    // Kennzahl "Mit Konto": Gäste mit Konto im Gästeportal.
    public long anzahlMitKonto() {
        return gastprofilRepository.countByHatKontoTrue();
    }

    // Kennzahl "Heute geändert": wie viele verschiedene Gäste heute angelegt oder bearbeitet wurden.
    // Bekommt: heute. Gibt zurück: die Anzahl der Gäste.
    public long anzahlHeuteGeaendert(LocalDate heute) {
        return gastaenderungRepository.findByZeitpunktGreaterThanEqual(heute.atStartOfDay()).stream()
                .map(aenderung -> aenderung.getGast().getGastNr())
                .distinct()
                .count();
    }

    // Schreibt einen Eintrag ins Änderungsprotokoll: Gast, Art, angemeldete Person und Uhrzeit.
    private void protokollieren(Gast gast, Gastaenderung.Art art) {
        gastaenderungRepository.save(new Gastaenderung(gast, art, angemeldetePerson(), LocalDateTime.now()));
    }

    // Name der gerade angemeldeten Person, z. B. "Max Mitarbeiter" oder "Anna Schmidt (Gast)".
    // SecurityContextHolder: Spring Security merkt sich dort, wer bei dieser Anfrage angemeldet ist.
    // Ist niemand angemeldet (Testdaten beim Start, Tests), steht "System" im Protokoll.
    private String angemeldetePerson() {
        Authentication anmeldung = SecurityContextHolder.getContext().getAuthentication();
        if (anmeldung == null || !anmeldung.isAuthenticated() || anmeldung instanceof AnonymousAuthenticationToken) {
            return "System";
        }
        // Ein Gast ändert sein Profil selbst über das Gästeportal (UC21) → "(Gast)" dahinter.
        return benutzerRepository.findByEmailIgnoreCase(anmeldung.getName())
                .map(benutzer -> benutzer instanceof Gast ? benutzer.getVollerName() + " (Gast)" : benutzer.getVollerName())
                .orElse(anmeldung.getName());
    }

    // Lädt einen Gast über seine Gastnummer, z. B. um ihn in der Maske anzuzeigen (UC12, Schritt 4).
    // Bekommt: die Gastnummer.
    // Gibt zurück: den Gast mit seinem aktuellen Stand aus der Datenbank.
    // Wirft eine IllegalArgumentException, wenn es keinen Gast mit dieser Nummer gibt.
    public Gast ladeGast(int gastNr) {
        return gastprofilRepository.findById(gastNr)
                .orElseThrow(() -> new IllegalArgumentException("Es gibt keinen Gast mit der Gastnummer " + gastNr + "."));
    }

    // Prüft, ob die E-Mail-Adresse schon einem ANDEREN Benutzer gehört (UC12, Schritt 6).
    // Die eigene E-Mail des Gastes zählt nicht: Wer seine E-Mail nicht ändert, darf trotzdem speichern.
    // Bekommt: die Gastnummer des bearbeiteten Gastes und die eingegebene E-Mail-Adresse.
    // Gibt zurück: den anderen Benutzer (Gast oder Mitarbeiter) oder ein leeres Optional, wenn die E-Mail frei ist.
    public Optional<Benutzer> findeAnderenBenutzerMitEmail(int gastNr, String email) {
        // Gehört die E-Mail dem bearbeiteten Gast selbst, ist das kein Problem (filter → leeres Optional).
        return benutzerRepository.findByEmailIgnoreCase(bereinigeEmail(email))
                .filter(besitzer -> besitzer.getBenutzerId() != gastNr);
    }

    // Speichert die Änderungen an einem Gästeprofil (UC12, Schritte 5 bis 7).
    // Alle Felder sind änderbar, auch Name und Geburtsdatum (z. B. nach Heirat oder Tippfehler).
    // Gastnummer und "hat Konto" bleiben unverändert.
    // Bekommt: die Gastnummer und die geänderten Eingaben aus der Maske.
    // Gibt zurück: den gespeicherten Gast.
    // Wirft eine IllegalArgumentException, wenn eine Eingabe ungültig ist,
    // die E-Mail einem anderen Benutzer gehört (E1) oder es die Gastnummer nicht gibt.
    //
    // @Transactional: Gast und Adresse werden zusammen gespeichert oder gar nicht.
    @Transactional
    public Gast gastprofilBearbeiten(int gastNr, GastDaten daten) {
        // Schritt 5: dieselben Regeln wie beim Anlegen (UC11).
        pruefeEingaben(daten);

        // Den Gast mit seinem aktuellen Stand laden.
        Gast gast = ladeGast(gastNr);

        // Schritt 6: Gehört die E-Mail einem anderen Gast oder Mitarbeiter? → E1, nichts speichern.
        pruefe(findeAnderenBenutzerMitEmail(gastNr, daten.email()).isEmpty(),
                "Die E-Mail-Adresse " + bereinigeEmail(daten.email()) + " gehört bereits zu einem anderen Benutzer.");

        // Schritt 7: Änderungen übernehmen. Stammdaten (Name, Geburtsdatum) ...
        gast.setVorname(daten.vorname().trim());
        gast.setNachname(daten.nachname().trim());
        gast.setGeburtsdatum(daten.geburtsdatum());

        // ... und Kontaktdaten. Leere optionale Felder werden zu null (wie beim Anlegen).
        gast.setEmail(bereinigeEmail(daten.email()));
        gast.setTelefon(leerWirdNull(daten.telefon()));
        gast.setPraeferenzen(leerWirdNull(daten.praeferenzen()));

        // Anschrift: Die vorhandene Adresse wird geändert, nicht ersetzt.
        // So bleibt keine alte Adresse ohne Besitzer in der Tabelle "adresse" zurück.
        if (gast.getAdresse() == null) {
            gast.setAdresse(erstelleAdresse(daten));
        } else {
            aktualisiereAdresse(gast.getAdresse(), daten);
        }

        // Speichern, im Protokoll vermerken und den aktuellen Stand zurückgeben.
        Gast gespeichert = gastprofilRepository.save(gast);
        protokollieren(gespeichert, Gastaenderung.Art.BEARBEITET);
        return gespeichert;
    }

    // ---------- Hilfsmethoden (nur innerhalb dieser Klasse) ----------

    // Wirft einen Fehler, wenn ein Pflichtfeld leer ist.
    // Bekommt: den eingegebenen Text und die Fehlermeldung für den Mitarbeiter.
    // Gibt nichts zurück.
    private void pruefePflichtfeld(String eingabe, String fehlermeldung) {
        // isBlank() ist true bei "" und bei Text, der nur aus Leerzeichen besteht.
        pruefe(eingabe != null && !eingabe.isBlank(), fehlermeldung);
    }

    // Wirft einen Fehler mit der Meldung für den Mitarbeiter, wenn die Bedingung NICHT erfüllt ist.
    // Bekommt: ob alles in Ordnung ist und die Fehlermeldung. Gibt nichts zurück.
    private void pruefe(boolean inOrdnung, String fehlermeldung) {
        if (!inOrdnung) {
            throw new IllegalArgumentException(fehlermeldung);
        }
    }

    // Einfache Formatprüfung: genau ein @, davor etwas, danach eine Domain mit Punkt
    // und einer Endung aus mindestens zwei Buchstaben (.de, .com ...).
    // Ob es die Adresse wirklich gibt, kann man so nicht prüfen. Das reicht für Tippfehler.
    // Bekommt: die E-Mail-Adresse. Gibt zurück: true, wenn das Format passt.
    private boolean istGueltigeEmail(String email) {
        // [^@\\s]+ heißt: ein oder mehr Zeichen, die kein @ und kein Leerzeichen sind.
        return bereinigeEmail(email).matches("[^@\\s]+@[^@\\s]+\\.[a-z]{2,}");
    }

    // Prüft, ob ein Text (ohne Leerzeichen am Rand) zu einer Regel passt.
    // Bekommt: den Text und die Regel (Regex). Gibt zurück: true, wenn er passt.
    private boolean passt(String eingabe, String regel) {
        return eingabe != null && eingabe.trim().matches(regel);
    }

    // Zählt die Ziffern in einem Text, z. B. "+49 521 123456" → 11.
    private int anzahlZiffern(String text) {
        return (int) text.chars().filter(Character::isDigit).count();
    }

    // Zählt die Buchstaben in einem Text, z. B. "Straße des 17. Juni" → 13.
    private int anzahlBuchstaben(String text) {
        return (int) text.chars().filter(Character::isLetter).count();
    }

    // true, wenn die Zahl zwischen min und max liegt (beide eingeschlossen).
    private boolean zwischen(int zahl, int min, int max) {
        return zahl >= min && zahl <= max;
    }

    // Entfernt Leerzeichen am Rand und schreibt alles klein: " Max@Web.DE " → "max@web.de".
    // So gilt dieselbe Adresse auch bei anderer Schreibweise als gleich.
    // Bekommt: die E-Mail-Adresse. Gibt zurück: die bereinigte Adresse.
    private String bereinigeEmail(String email) {
        return email.trim().toLowerCase();
    }

    // Macht aus einem leeren Feld null, sonst den Text ohne Leerzeichen am Rand.
    // Bekommt: den eingegebenen Text. Gibt zurück: den Text oder null.
    private String leerWirdNull(String eingabe) {
        return eingabe == null || eingabe.isBlank() ? null : eingabe.trim();
    }

    // Baut aus den Eingaben eine Adresse. Ist kein Land angegeben, wird "Deutschland" eingetragen.
    // Bekommt: die Eingaben aus der Maske. Gibt zurück: die neue Adresse (noch nicht gespeichert).
    // Öffentlich, damit auch die Selbstregistrierung (RegistrationService) dieselbe Adresse baut.
    public Adresse erstelleAdresse(GastDaten daten) {
        return new Adresse(daten.strasse().trim(), daten.hausnummer().trim(), daten.plz().trim(), daten.ort().trim(),
                landOderStandard(daten));
    }

    // Das eingegebene Land, oder "Deutschland", wenn das Feld leer ist.
    private String landOderStandard(GastDaten daten) {
        String land = leerWirdNull(daten.land());
        return land == null ? STANDARD_LAND : land;
    }

    // Überschreibt die Felder einer vorhandenen Adresse mit den neuen Eingaben (UC12).
    // Ist kein Land angegeben, wird "Deutschland" eingetragen (wie in erstelleAdresse).
    // Bekommt: die vorhandene Adresse und die Eingaben aus der Maske. Gibt nichts zurück.
    private void aktualisiereAdresse(Adresse adresse, GastDaten daten) {
        adresse.setStrasse(daten.strasse().trim());
        adresse.setHausnummer(daten.hausnummer().trim());
        adresse.setPlz(daten.plz().trim());
        adresse.setOrt(daten.ort().trim());
        adresse.setLand(landOderStandard(daten));
    }
}
