package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Adresse;
import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.hsbi.hotelverwaltung.domain.Rolle;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hsbi.hotelverwaltung.domain.TokenZweck;
import com.hsbi.hotelverwaltung.mail.MailService;
import com.hsbi.hotelverwaltung.registrierung.TokenService;
import org.springframework.beans.factory.annotation.Value;
import java.util.Optional;
import java.util.List;
import java.time.LocalDate;

/**
 * Regeln zur Mitarbeiterverwaltung durch die Hotelleitung (UC28 bis UC30).
 *
 * Begriffe:
 * Transactional: Alle Datenbankschritte der Methode gelten zusammen oder gar nicht.
 */
@Service
public class MitarbeiterService {

    private final MitarbeiterRepository mitarbeiterRepository;
    private final BenutzerRepository benutzerRepository;
    private final TokenService tokenService;
    private final MailService mailService;
    private final String basisUrl;

    public MitarbeiterService(MitarbeiterRepository mitarbeiterRepository,
                              BenutzerRepository benutzerRepository,
                              TokenService tokenService,
                              MailService mailService,
                              @Value("${hotel.basis-url}") String basisUrl) {
        this.mitarbeiterRepository = mitarbeiterRepository;
        this.benutzerRepository = benutzerRepository;
        this.tokenService = tokenService;
        this.mailService = mailService;
        this.basisUrl = basisUrl;
    }

    // Für die Liste auf der Seite "Mitarbeiter & Rollen".
    public List<Mitarbeiter> alleMitarbeiter() {
        return mitarbeiterRepository.findAllByOrderByNachnameAscVornameAsc();
    }

    // Legt einen Mitarbeiter ohne Passwort an (UC28). Das Konto bleibt gesperrt,
    // bis die Person über ihren Link ein Passwort festgelegt hat.
    @Transactional
    public Mitarbeiter anlegen(MitarbeiterDaten daten) {
        pruefeEingaben(daten);
        String email = daten.email().trim().toLowerCase();

        if (findeNachEmail(email).isPresent()) {
            throw new IllegalArgumentException("Die E-Mail-Adresse " + email + " ist bereits vergeben.");
        }

        Mitarbeiter neu = new Mitarbeiter(email, daten.vorname().trim(), daten.nachname().trim(),
                daten.rolle(), daten.eintrittsdatum());
        neu.setTelefon(daten.telefon() == null ? null : daten.telefon().trim());
        neu.setAdresse(erstelleAdresse(daten));
        Mitarbeiter gespeichert = mitarbeiterRepository.save(neu);
        linkSchicken(gespeichert);
        return gespeichert;
    }

    // Für UC28 E1: Die Seite zeigt damit an, wem die Adresse schon gehört.
    public Optional<Benutzer> findeNachEmail(String email) {
        return benutzerRepository.findByEmailIgnoreCase(email.trim());
    }

    // Ändert die Rolle (UC30). Sie wirkt ab der nächsten Anmeldung der Person.
    @Transactional
    public void rolleAendern(Integer personalNr, Rolle neueRolle) {
        if (neueRolle == null) {
            throw new IllegalArgumentException("Bitte eine Rolle auswählen.");
        }
        Mitarbeiter mitarbeiter = finde(personalNr);

        if (mitarbeiter.istHotelleitung() && neueRolle != Rolle.HOTELLEITUNG
                && !gibtEsEineAndereHotelleitung(mitarbeiter)) {
            throw new IllegalStateException("Es muss mindestens eine aktive Hotelleitung geben.");
        }
        // Kein save nötig: Am Ende der Transaktion wird die Änderung gespeichert.
        mitarbeiter.setRolle(neueRolle);
    }

    // Zählt nur Personen, die sich wirklich anmelden können.
    private boolean gibtEsEineAndereHotelleitung(Mitarbeiter ausser) {
        return mitarbeiterRepository.findByRolle(Rolle.HOTELLEITUNG).stream()
                .anyMatch(m -> !m.getPersonalNr().equals(ausser.getPersonalNr())
                        && m.isAktiv()
                        && m.getAustrittsdatum() == null);
    }

    // Ändert die Stammdaten (UC29). E-Mail und Rolle aus "daten" werden nicht übernommen.
    @Transactional
    public void bearbeiten(Integer personalNr, MitarbeiterDaten daten) {
        pruefeEingaben(daten);
        Mitarbeiter mitarbeiter = finde(personalNr);
        if (mitarbeiter.getAustrittsdatum() != null
                && daten.eintrittsdatum().isAfter(mitarbeiter.getAustrittsdatum())) {
            throw new IllegalArgumentException("Der Eintritt darf nicht nach dem Austritt liegen.");
        }

        mitarbeiter.setVorname(daten.vorname().trim());
        mitarbeiter.setNachname(daten.nachname().trim());
        mitarbeiter.setTelefon(daten.telefon() == null ? null : daten.telefon().trim());
        mitarbeiter.setEintrittsdatum(daten.eintrittsdatum());
        // Vorhandene Adresse ändern, sonst bliebe die alte ungenutzt in der Datenbank.
        Adresse neu = erstelleAdresse(daten);
        Adresse alt = mitarbeiter.getAdresse();
        if (alt == null) {
            mitarbeiter.setAdresse(neu);
        } else {
            alt.setStrasse(neu.getStrasse());
            alt.setHausnummer(neu.getHausnummer());
            alt.setPlz(neu.getPlz());
            alt.setOrt(neu.getOrt());
            alt.setLand(neu.getLand());
        }
    }

    // Trägt den Austritt ein (UC29 E1). Gelöscht wird nichts.
    @Transactional
    public void deaktivieren(Integer personalNr, LocalDate austrittsdatum) {
        if (austrittsdatum == null) {
            throw new IllegalArgumentException("Bitte ein Austrittsdatum eingeben.");
        }
        Mitarbeiter mitarbeiter = finde(personalNr);
        if (mitarbeiter.getEintrittsdatum() != null
                && austrittsdatum.isBefore(mitarbeiter.getEintrittsdatum())) {
            throw new IllegalArgumentException("Der Austritt darf nicht vor dem Eintritt liegen.");
        }
        if (mitarbeiter.istHotelleitung() && !gibtEsEineAndereHotelleitung(mitarbeiter)) {
            throw new IllegalStateException("Es muss mindestens eine aktive Hotelleitung geben.");
        }
        mitarbeiter.setAustrittsdatum(austrittsdatum);
    }

    private Mitarbeiter finde(Integer personalNr) {
        return mitarbeiterRepository.findById(personalNr)
                .orElseThrow(() -> new IllegalArgumentException("Diesen Mitarbeiter gibt es nicht."));
    }

    private void linkSchicken(Mitarbeiter mitarbeiter) {
        String geheimnis = tokenService.erzeugen(mitarbeiter, TokenZweck.PASSWORT_SETZEN);
        mailService.sendeEinladung(mitarbeiter.getEmail(), mitarbeiter.getVorname(),
                basisUrl + "/passwort-setzen?token=" + geheimnis);
    }

    private void pruefeEingaben(MitarbeiterDaten daten) {
        pruefePflichtfeld(daten.vorname(), "Bitte einen Vornamen eingeben.");
        pruefePflichtfeld(daten.nachname(), "Bitte einen Nachnamen eingeben.");
        pruefePflichtfeld(daten.email(), "Bitte eine E-Mail-Adresse eingeben.");
        // Ein @, davor etwas, danach eine Domain mit Punkt.
        if (!daten.email().trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Bitte eine gültige E-Mail-Adresse eingeben.");
        }
        pruefePflichtfeld(daten.strasse(), "Bitte eine Straße eingeben.");
        pruefePflichtfeld(daten.hausnummer(), "Bitte eine Hausnummer eingeben.");
        pruefePflichtfeld(daten.plz(), "Bitte eine Postleitzahl eingeben.");
        pruefePflichtfeld(daten.ort(), "Bitte einen Ort eingeben.");
        if (daten.eintrittsdatum() == null) {
            throw new IllegalArgumentException("Bitte ein Eintrittsdatum eingeben.");
        }
        if (daten.rolle() == null) {
            throw new IllegalArgumentException("Bitte eine Rolle auswählen.");
        }
    }

    private void pruefePflichtfeld(String wert, String fehlermeldung) {
        if (wert == null || wert.isBlank()) {
            throw new IllegalArgumentException(fehlermeldung);
        }
    }

    // Ohne Angabe gilt Deutschland, wie beim Gästeprofil.
    private Adresse erstelleAdresse(MitarbeiterDaten daten) {
        String land = daten.land() == null || daten.land().isBlank()
                ? "Deutschland" : daten.land().trim();
        return new Adresse(daten.strasse().trim(), daten.hausnummer().trim(),
                daten.plz().trim(), daten.ort().trim(), land);
    }
}