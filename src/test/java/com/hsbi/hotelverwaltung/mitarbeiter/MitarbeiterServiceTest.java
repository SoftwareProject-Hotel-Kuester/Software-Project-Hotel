// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.hsbi.hotelverwaltung.domain.Rolle;
import com.hsbi.hotelverwaltung.mail.MailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import com.hsbi.hotelverwaltung.registrierung.RegistrationService;
import com.hsbi.hotelverwaltung.security.BenutzerDetailsService;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests für den MitarbeiterService. Docker Desktop muss laufen (echte Datenbank).
// Der MailService ist eine Attrappe, es wird nichts verschickt.
// Die E-Mails enden auf "@ma-test.de", die gibt es in den Testdaten nicht.
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@Transactional
class MitarbeiterServiceTest {

    @Autowired
    private MitarbeiterService mitarbeiterService;
    @MockitoBean
    private MailService mailService;
    @Autowired
    private RegistrationService registrationService;
    @Autowired
    private BenutzerDetailsService benutzerDetailsService;
    @Autowired
    private MitarbeiterRepository mitarbeiterRepository;

    // Gültige Eingaben. Nur die E-Mail wechselt von Test zu Test.
    private MitarbeiterDaten daten(String email) {
        return new MitarbeiterDaten("Nina", "Neu", email, "0521 1234",
                "Hauptstraße", "1", "33602", "Bielefeld", "",
                LocalDate.of(2026, 12, 1), Rolle.MITARBEITER);
    }

    @Test
    void neuerMitarbeiterHatKeinPasswortUndBekommtEineEinladung() {
        Mitarbeiter neu = mitarbeiterService.anlegen(daten(" Nina@MA-Test.de "));

        assertEquals("nina@ma-test.de", neu.getEmail());
        assertEquals(Rolle.MITARBEITER, neu.getRolle());
        assertNull(neu.getPasswort());
        assertFalse(neu.isAktiv());
        // Leeres Land wird zu Deutschland.
        assertEquals("Deutschland", neu.getAdresse().getLand());
        verify(mailService).sendeEinladung(eq("nina@ma-test.de"), eq("Nina"),
                contains("/passwort-setzen?token="));
    }

    @Test
    void vergebeneEmailWirdAbgelehnt() {
        mitarbeiterService.anlegen(daten("doppelt@ma-test.de"));

        assertThrows(IllegalArgumentException.class,
                () -> mitarbeiterService.anlegen(daten("DOPPELT@ma-test.de")));
    }

    // Legt die einzige aktive Hotelleitung an.
    private Mitarbeiter einzigeHotelleitung() {
        mitarbeiterRepository.findByRolle(Rolle.HOTELLEITUNG)
                .forEach(m -> m.setRolle(Rolle.MITARBEITER));
        Mitarbeiter leitung = mitarbeiterService.anlegen(daten("einzig@ma-test.de"));
        leitung.setRolle(Rolle.HOTELLEITUNG);
        leitung.setAktiv(true);
        return leitung;
    }

    @Test
    void letzteHotelleitungBehaeltIhreRolle() {
        Mitarbeiter leitung = einzigeHotelleitung();
        // Eine eingeladene, noch nicht aktive Leitung zählt nicht.
        mitarbeiterService.anlegen(daten("eingeladen@ma-test.de")).setRolle(Rolle.HOTELLEITUNG);

        assertThrows(IllegalStateException.class,
                () -> mitarbeiterService.rolleAendern(leitung.getPersonalNr(), Rolle.MITARBEITER));
        assertEquals(Rolle.HOTELLEITUNG, leitung.getRolle());
    }

    @Test
    void mitZweiterAktiverLeitungKlapptDerWechsel() {
        Mitarbeiter leitung = einzigeHotelleitung();
        Mitarbeiter zweite = mitarbeiterService.anlegen(daten("zweite@ma-test.de"));
        mitarbeiterService.rolleAendern(zweite.getPersonalNr(), Rolle.HOTELLEITUNG);
        zweite.setAktiv(true);

        mitarbeiterService.rolleAendern(leitung.getPersonalNr(), Rolle.MITARBEITER);

        assertEquals(Rolle.MITARBEITER, leitung.getRolle());
    }

    // Mitarbeiter, der sich anmelden kann.
    private Mitarbeiter aktiverMitarbeiter(String email) {
        Mitarbeiter neu = mitarbeiterService.anlegen(daten(email));
        neu.setEintrittsdatum(LocalDate.now().minusYears(1));
        neu.setPasswort("hash");
        neu.setAktiv(true);
        return neu;
    }

    @Test
    void bearbeitenAendertStammdatenAberNichtDieEmail() {
        Mitarbeiter neu = mitarbeiterService.anlegen(daten("alt@ma-test.de"));

        mitarbeiterService.bearbeiten(neu.getPersonalNr(), new MitarbeiterDaten("Nora", "Anders",
                "andere@ma-test.de", "0521 9999", "Nebenweg", "7", "33604", "Bielefeld", "",
                LocalDate.of(2026, 11, 1), Rolle.HOTELLEITUNG));

        assertEquals("Nora Anders", neu.getVollerName());
        assertEquals("Nebenweg", neu.getAdresse().getStrasse());
        assertEquals("alt@ma-test.de", neu.getEmail());
        assertEquals(Rolle.MITARBEITER, neu.getRolle());
    }

    @Test
    void abDemAustrittsdatumIstDasKontoGesperrt() {
        Mitarbeiter neu = aktiverMitarbeiter("heute@ma-test.de");

        mitarbeiterService.deaktivieren(neu.getPersonalNr(), LocalDate.now());

        assertFalse(benutzerDetailsService.loadUserByUsername("heute@ma-test.de").isEnabled());
    }

    @Test
    void vorDemAustrittsdatumBleibtDasKontoOffen() {
        Mitarbeiter neu = aktiverMitarbeiter("spaeter@ma-test.de");

        mitarbeiterService.deaktivieren(neu.getPersonalNr(), LocalDate.now().plusDays(1));

        assertTrue(benutzerDetailsService.loadUserByUsername("spaeter@ma-test.de").isEnabled());
    }

    @Test
    void letzteHotelleitungKannNichtDeaktiviertWerden() {
        Mitarbeiter leitung = einzigeHotelleitung();

        assertThrows(IllegalStateException.class,
                () -> mitarbeiterService.deaktivieren(leitung.getPersonalNr(), LocalDate.now().plusYears(1)));
    }

    @Test
    void ueberDenLinkKannSichDerMitarbeiterAnmelden() {
        mitarbeiterService.anlegen(new MitarbeiterDaten("Lukas", "Leiter", "chef@ma-test.de", null,
                "Hauptstraße", "1", "33602", "Bielefeld", "Deutschland",
                LocalDate.of(2026, 12, 1), Rolle.HOTELLEITUNG));

        // Den Link aus der Attrappe holen und nur den Teil hinter "token=" behalten.
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendeEinladung(eq("chef@ma-test.de"), eq("Lukas"), link.capture());
        String geheimnis = link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());

        assertTrue(registrationService.passwortSetzen(geheimnis, "Sicher1234!"));

        UserDetails konto = benutzerDetailsService.loadUserByUsername("chef@ma-test.de");
        assertTrue(konto.isEnabled());
        assertTrue(konto.getAuthorities().stream()
                .anyMatch(recht -> recht.getAuthority().equals("ROLE_HOTELLEITUNG")));
    }
}