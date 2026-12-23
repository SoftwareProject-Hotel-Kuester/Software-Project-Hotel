// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.domain.BestaetigungsToken;
import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.TokenZweck;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.mail.MailService;
import com.hsbi.hotelverwaltung.registrierung.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

// Fachlogik für UC21 BearbeiteEigenesProfil.
// Eigene Klasse statt GaesteportalService, weil es hier nicht um Buchungen geht.
//
// Ablauf: ProfilView → ProfilService → GastService (UC12) → Datenbank.
// Die Regeln für gültige Eingaben stehen schon im GastService. Wir nutzen sie mit,
// damit Gast und Mitarbeiter dieselben Regeln haben.
//
// Unterschied zu UC12 (Mitarbeiter):
// - Name und Geburtsdatum darf der Gast nicht ändern.
// - Eine neue E-Mail-Adresse gilt erst, wenn der Gast sie über einen Link bestätigt (E1).
@Service
public class ProfilService {

    private final GastService gastService;
    private final TokenService tokenService;
    private final MailService mailService;
    private final BenutzerRepository benutzerRepository;

    // Basisadresse der App für den Link in der Mail, z. B. http://localhost:8080
    private final String basisUrl;

    // Konstruktor: Spring übergibt alle Objekte automatisch.
    // @Value: Spring trägt den Wert hotel.basis-url aus der application.yaml ein.
    public ProfilService(GastService gastService, TokenService tokenService, MailService mailService,
                         BenutzerRepository benutzerRepository,
                         @Value("${hotel.basis-url}") String basisUrl) {
        this.gastService = gastService;
        this.tokenService = tokenService;
        this.mailService = mailService;
        this.benutzerRepository = benutzerRepository;
        this.basisUrl = basisUrl;
    }

    // UC21 Schritt 4 und 5: Eingaben prüfen und speichern.
    // Bekommt: den angemeldeten Gast und die Eingaben aus dem Formular.
    // Gibt zurück: true, wenn sich die E-Mail-Adresse geändert hat und ein Bestätigungslink
    //   verschickt wurde (E1). Dann zeigt die Seite einen Hinweis dazu.
    // Wirft eine IllegalArgumentException mit fertiger Meldung, wenn die Änderung
    //   nicht erlaubt ist (E2), z. B. leeres Pflichtfeld, falsches E-Mail-Format,
    //   E-Mail gehört schon jemand anderem oder Name/Geburtsdatum wurden verändert.
    public boolean profilSpeichern(Gast gast, GastDaten eingaben) {
        // Schritt 4: Eingaben mit denselben Regeln wie in UC11/UC12 prüfen.
        gastService.pruefeEingaben(eingaben);

        // E2: Name und Geburtsdatum darf nur ein Mitarbeiter ändern.
        // Die Felder sind im Formular schreibgeschützt. Die Prüfung hier sorgt dafür,
        // dass es auch dann nicht geht, wenn jemand die Oberfläche umgeht.
        if (!eingaben.vorname().trim().equals(gast.getVorname())
                || !eingaben.nachname().trim().equals(gast.getNachname())
                || !Objects.equals(eingaben.geburtsdatum(), gast.getGeburtsdatum())) {
            throw new IllegalArgumentException(
                    "Name und Geburtsdatum kann nur das Hotel ändern. Bitte wenden Sie sich an die Rezeption.");
        }

        // Hat der Gast eine neue E-Mail-Adresse eingegeben?
        String neueEmail = eingaben.email().trim().toLowerCase();
        boolean emailGeaendert = !neueEmail.equalsIgnoreCase(gast.getEmail());

        // E2: Gehört die neue Adresse schon einem anderen Gast oder Mitarbeiter?
        if (emailGeaendert && gastService.findeAnderenBenutzerMitEmail(gast.getGastNr(), neueEmail).isPresent()) {
            throw new IllegalArgumentException("Die E-Mail-Adresse " + neueEmail + " ist schon vergeben.");
        }

        // Schritt 5: Speichern über UC12. Die E-Mail bleibt dabei vorerst die alte,
        // denn die neue gilt erst nach dem Klick auf den Link (E1).
        GastDaten zuSpeichern = new GastDaten(gast.getVorname(), gast.getNachname(), gast.getGeburtsdatum(),
                gast.getEmail(), eingaben.telefon(), eingaben.strasse(), eingaben.hausnummer(),
                eingaben.plz(), eingaben.ort(), eingaben.land(), eingaben.praeferenzen());
        gastService.gastprofilBearbeiten(gast.getGastNr(), zuSpeichern);

        // E1 Schritt 5: Bestätigungslink an die NEUE Adresse schicken.
        if (emailGeaendert) {
            String geheimnis = tokenService.erzeugen(gast, TokenZweck.EMAIL_AENDERN, neueEmail);
            mailService.sendeEmailAenderungsLink(neueEmail, gast.getVorname(),
                    basisUrl + "/" + EmailBestaetigenView.ROUTE + "?token=" + geheimnis);
        }
        return emailGeaendert;
    }

    // UC21 E1 Schritt 6 und 7: Der Gast hat den Link geöffnet. Die neue Adresse wird übernommen
    // und ist ab jetzt sein Anmeldename.
    // Bekommt: das Geheimnis aus dem Link.
    // Gibt zurück: die neue E-Mail-Adresse, oder ein leeres Optional, wenn der Link ungültig,
    //   abgelaufen oder schon benutzt ist oder die Adresse inzwischen jemand anderem gehört.
    // @Transactional: Token einlösen und E-Mail speichern passieren zusammen oder gar nicht.
    @Transactional
    public Optional<String> emailAenderungBestaetigen(String geheimnis) {
        Optional<BestaetigungsToken> token = tokenService.einloesenToken(geheimnis, TokenZweck.EMAIL_AENDERN);
        if (token.isEmpty()) {
            return Optional.empty();
        }

        Benutzer benutzer = token.get().getBenutzer();
        String neueEmail = token.get().getNeueEmail();

        // Seit dem Versand des Links kann sich jemand anderes mit dieser Adresse registriert haben.
        Optional<Benutzer> besitzer = benutzerRepository.findByEmailIgnoreCase(neueEmail);
        if (besitzer.isPresent() && !besitzer.get().getBenutzerId().equals(benutzer.getBenutzerId())) {
            return Optional.empty();
        }

        benutzer.setEmail(neueEmail);
        benutzerRepository.save(benutzer);
        return Optional.of(neueEmail);
    }
}
