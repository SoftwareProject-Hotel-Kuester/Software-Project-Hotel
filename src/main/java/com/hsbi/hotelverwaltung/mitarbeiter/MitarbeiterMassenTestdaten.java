package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Adresse;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.hsbi.hotelverwaltung.domain.Rolle;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Legt beim Start 5 weitere Mitarbeiter an, mit denen man sich anmelden kann.
 * Alle haben das Passwort "Passwort". Nur für die Entwicklung gedacht.
 *
 * Begriffe:
 * - Vier Mitarbeiter und eine zweite Hotelleitung. Max Mitarbeiter und Lena Leitung
 *   aus BenutzerTestdaten bleiben unverändert.
 * - Die Mitarbeiter sind freigeschaltet (aktiv = true) und haben kein Austrittsdatum.
 * - Wir speichern sie direkt über das Repository. Der MitarbeiterService würde dagegen
 *   eine Einladungsmail verschicken und kein Passwort setzen.
 *
 * Jeder Mitarbeiter wird einzeln geprüft: Gibt es seine E-Mail schon, wird er übersprungen.
 */
@Component
public class MitarbeiterMassenTestdaten implements CommandLineRunner {

    // Gemeinsames Passwort aller Mitarbeiter hier, nur lokal verwenden.
    private static final String TEST_PASSWORT = "Passwort";

    // Eine Zeile der Tabelle unten.
    private record Eintrag(String vorname, String nachname, String email, Rolle rolle, String eintritt,
                           String telefon, String strasse, String hausnummer, String plz, String ort) {
    }

    private static final List<Eintrag> MITARBEITER = List.of(
            new Eintrag("Sabine", "Kramer", "sabine.kramer@sparrenhof.test", Rolle.HOTELLEITUNG, "2018-04-01",
                    "0521 998801", "Detmolder Straße", "45", "33604", "Bielefeld"),
            new Eintrag("Jens", "Albrecht", "jens.albrecht@sparrenhof.test", Rolle.MITARBEITER, "2021-09-01",
                    "0521 998802", "Jöllenbecker Straße", "120", "33613", "Bielefeld"),
            new Eintrag("Petra", "Sommer", "petra.sommer@sparrenhof.test", Rolle.MITARBEITER, "2023-02-15",
                    "0521 998803", "Stapenhorststraße", "8", "33615", "Bielefeld"),
            new Eintrag("Dennis", "Lorenz", "dennis.lorenz@sparrenhof.test", Rolle.MITARBEITER, "2024-06-01",
                    "0521 998804", "Herforder Straße", "77", "33602", "Bielefeld"),
            new Eintrag("Aylin", "Kaya", "aylin.kaya@sparrenhof.test", Rolle.MITARBEITER, "2025-10-01",
                    "0521 998805", "Teutoburger Straße", "31", "33607", "Bielefeld")
    );

    private final BenutzerRepository benutzerRepository;
    private final MitarbeiterRepository mitarbeiterRepository;
    private final PasswordEncoder passwordEncoder;

    // Spring übergibt alle drei automatisch.
    public MitarbeiterMassenTestdaten(BenutzerRepository benutzerRepository,
                                      MitarbeiterRepository mitarbeiterRepository,
                                      PasswordEncoder passwordEncoder) {
        this.benutzerRepository = benutzerRepository;
        this.mitarbeiterRepository = mitarbeiterRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // Das Hashen ist absichtlich langsam. Darum einmal rechnen und für alle benutzen.
        String hash = passwordEncoder.encode(TEST_PASSWORT);

        for (Eintrag e : MITARBEITER) {
            if (benutzerRepository.findByEmailIgnoreCase(e.email()).isPresent()) {
                continue;
            }

            Mitarbeiter mitarbeiter = new Mitarbeiter(e.email(), e.vorname(), e.nachname(),
                    e.rolle(), LocalDate.parse(e.eintritt()));
            mitarbeiter.setTelefon(e.telefon());
            mitarbeiter.setAdresse(new Adresse(e.strasse(), e.hausnummer(), e.plz(), e.ort(), "Deutschland"));
            mitarbeiter.setPasswort(hash);
            mitarbeiter.setAktiv(true);
            mitarbeiterRepository.save(mitarbeiter);
        }
    }
}
