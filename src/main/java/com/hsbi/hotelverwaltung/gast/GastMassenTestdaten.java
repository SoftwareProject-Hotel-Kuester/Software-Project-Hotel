package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.GastRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Legt beim Start 30 Gäste an, mit denen man sich anmelden kann.
 * Alle haben das Passwort "Passwort". Nur für die Entwicklung gedacht.
 *
 * Begriffe:
 * - Die E-Mail wird aus dem Namen gebaut: Julia Fischer wird zu julia.fischer@example.com.
 * - Die Gäste haben ein Konto (hatKonto = true) und sind freigeschaltet (aktiv = true).
 *   Sonst könnten sie sich nicht anmelden.
 *
 * Die Gäste stehen im Code, damit alle im Team nach einem git pull dieselben Gäste haben.
 * Jeder Gast wird einzeln geprüft: Gibt es seine E-Mail schon, wird er übersprungen.
 * Der Start funktioniert also auch mehrmals hintereinander.
 */
@Component
public class GastMassenTestdaten implements CommandLineRunner {

    // Gemeinsames Passwort aller Gäste hier. Mindestens 8 Zeichen, wie bei der Registrierung.
    private static final String TEST_PASSWORT = "Passwort";

    private static final String MAIL_ENDUNG = "@example.com";

    // Eine Zeile der Tabelle unten. Leere Texte ("") bei Telefon, Land und Wünschen
    // speichert der GastService als "nicht angegeben". Ein leeres Land wird zu Deutschland.
    private record Eintrag(String vorname, String nachname, String geburtsdatum,
                           String strasse, String hausnummer, String plz, String ort,
                           String land, String telefon, String praeferenzen) {
    }

    // Abwechslungsreich gemischt: mit und ohne Telefon, mit und ohne Wünsche, auch aus dem Ausland.
    // Namen ohne Umlaute, weil sie in der E-Mail-Adresse vorkommen.
    private static final List<Eintrag> GAESTE = List.of(
            new Eintrag("Julia", "Fischer", "1988-04-12", "Lindenallee", "7", "33602", "Bielefeld", "", "0521 334455", ""),
            new Eintrag("Markus", "Weber", "1975-09-30", "Gartenweg", "14", "33615", "Bielefeld", "", "0171 2345678", "Zimmer nah am Aufzug"),
            new Eintrag("Katrin", "Meyer", "1993-01-18", "Ringstraße", "22", "32423", "Minden", "", "", ""),
            new Eintrag("Stefan", "Wagner", "1969-12-05", "Kirchplatz", "3", "33098", "Paderborn", "", "05251 998877", "Nichtraucherzimmer"),
            new Eintrag("Nina", "Schulz", "2001-06-25", "Waldstraße", "41", "32756", "Detmold", "", "0176 5551234", ""),
            new Eintrag("Oliver", "Braun", "1982-03-09", "Schillerstraße", "9", "44135", "Dortmund", "", "0231 778899", "spätes Frühstück"),
            new Eintrag("Laura", "Zimmermann", "1996-08-14", "Mühlenweg", "18", "48143", "Münster", "", "0251 123987", ""),
            new Eintrag("Daniel", "Krause", "1979-11-02", "Poststraße", "6", "30159", "Hannover", "", "", "ruhiges Zimmer"),
            new Eintrag("Sarah", "Lange", "1990-05-27", "Bergstraße", "30", "50667", "Köln", "", "0221 445566", "Zimmer mit Balkon"),
            new Eintrag("Tobias", "Schmitt", "1985-10-19", "Neumarkt", "2", "04109", "Leipzig", "", "0160 3344556", ""),
            new Eintrag("Anja", "Hartmann", "1971-02-08", "Rosenweg", "11", "20095", "Hamburg", "", "040 223344", "hohe Etage"),
            new Eintrag("Florian", "Koch", "1994-07-31", "Hafenstraße", "5", "28195", "Bremen", "", "", ""),
            new Eintrag("Melanie", "Bauer", "1987-12-23", "Sonnenallee", "77", "12045", "Berlin", "", "030 556677", "allergikerfreundliches Zimmer"),
            new Eintrag("Patrick", "Schwarz", "1999-04-04", "Bahnhofstraße", "20", "80335", "München", "", "0172 8889990", ""),
            new Eintrag("Christina", "Huber", "1963-09-16", "Dorfstraße", "8", "6020", "Innsbruck", "Österreich", "+43 512 345678", "Zimmer zum Garten"),
            new Eintrag("Lukas", "Gruber", "1991-01-29", "Ringstraße", "15", "5020", "Salzburg", "Österreich", "+43 664 1234567", ""),
            new Eintrag("Anna", "Keller", "1984-06-06", "Bahnhofplatz", "4", "8001", "Zürich", "Schweiz", "+41 44 1234567", "ruhiges Zimmer"),
            new Eintrag("Reto", "Brunner", "1977-03-21", "Marktgasse", "12", "3011", "Bern", "Schweiz", "", ""),
            new Eintrag("Pieter", "Jansen", "1968-08-08", "Kerkstraat", "25", "1012 AB", "Amsterdam", "Niederlande", "+31 20 1234567", ""),
            new Eintrag("Femke", "Bakker", "1995-11-13", "Dorpsstraat", "41", "3511 CV", "Utrecht", "Niederlande", "+31 6 87654321", "vegetarisches Frühstück"),
            new Eintrag("Camille", "Dubois", "1986-02-17", "Rue de la Paix", "10", "75002", "Paris", "Frankreich", "+33 1 23456789", ""),
            new Eintrag("Piotr", "Kowalski", "1980-10-10", "ulica Długa", "15", "80-831", "Gdańsk", "Polen", "+48 58 1234567", ""),
            new Eintrag("Giulia", "Rossi", "1992-05-05", "Via Roma", "33", "50123", "Florenz", "Italien", "+39 055 123456", "Zimmer mit Aussicht"),
            new Eintrag("Carlos", "Garcia", "1974-07-19", "Calle Mayor", "8", "28013", "Madrid", "Spanien", "", ""),
            new Eintrag("Emma", "Larsen", "1998-09-02", "Nyhavn", "17", "1051", "Kopenhagen", "Dänemark", "+45 33 123456", ""),
            new Eintrag("James", "Walker", "1966-01-14", "High Street", "52", "CB2 1LA", "Cambridge", "Großbritannien", "+44 1223 123456", "Wasserkocher im Zimmer"),
            new Eintrag("Hannah", "Vogel", "1989-03-28", "Eichenweg", "3", "33330", "Gütersloh", "", "05241 667788", ""),
            new Eintrag("Jonas", "Frank", "2002-12-12", "Uferstraße", "19", "33607", "Bielefeld", "", "0151 2223334", ""),
            new Eintrag("Elisabeth", "Roth", "1958-04-30", "Lindenstraße", "1", "32052", "Herford", "", "05221 112233", "Erdgeschoss, keine Treppen"),
            new Eintrag("Murat", "Demir", "1983-08-24", "Königsstraße", "27", "70173", "Stuttgart", "", "0711 998877", "")
    );

    private final GastService gastService;
    private final GastRepository gastRepository;
    private final PasswordEncoder passwordEncoder;

    // Spring übergibt alle drei automatisch.
    public GastMassenTestdaten(GastService gastService, GastRepository gastRepository,
                               PasswordEncoder passwordEncoder) {
        this.gastService = gastService;
        this.gastRepository = gastRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // E-Mail-Adressen aller 30 Gäste. Die Buchungs-Testdaten brauchen sie, um Gäste zu finden.
    public List<String> alleEmails() {
        return GAESTE.stream()
                .map(e -> (e.vorname() + "." + e.nachname()).toLowerCase() + MAIL_ENDUNG)
                .toList();
    }

    @Override
    public void run(String... args) {
        // Das Hashen ist absichtlich langsam (Schutz gegen Raten). Darum einmal rechnen
        // und den Hash für alle 30 Gäste benutzen, sonst dauert der Start spürbar länger.
        String hash = passwordEncoder.encode(TEST_PASSWORT);

        for (Eintrag e : GAESTE) {
            String email = (e.vorname() + "." + e.nachname()).toLowerCase() + MAIL_ENDUNG;
            if (gastService.emailIstVergeben(email)) {
                continue;
            }

            // Über den GastService anlegen, damit dieselben Prüfungen gelten wie in der Maske.
            Gast gast = gastService.gastprofilAnlegen(new GastDaten(
                    e.vorname(), e.nachname(), LocalDate.parse(e.geburtsdatum()), email, e.telefon(),
                    e.strasse(), e.hausnummer(), e.plz(), e.ort(), e.land(), e.praeferenzen()), false);

            // Der Service legt Gäste ohne Konto an (UC11). Hier machen wir daraus Gäste mit Login.
            gast.setPasswort(hash);
            gast.setHatKonto(true);
            gast.setAktiv(true);
            gastRepository.save(gast);
        }
    }
}
