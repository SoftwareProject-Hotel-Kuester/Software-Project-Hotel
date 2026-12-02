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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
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

    @Test
    void mitGesetztemPasswortGibtEsKeinenNeuenLink() {
        Mitarbeiter neu = mitarbeiterService.anlegen(daten("fertig@ma-test.de"));
        // Irgendein Wert reicht, der Service prüft nur, ob ein Passwort da ist.
        neu.setPasswort("hash");

        assertThrows(IllegalStateException.class,
                () -> mitarbeiterService.linkErneutSenden(neu.getPersonalNr()));
        // Nur die Einladung vom Anlegen, keine zweite.
        verify(mailService, times(1)).sendeEinladung(any(), any(), any());
    }

    @Test
    void nachEinemAustrittGibtEsKeinenNeuenLink() {
        Mitarbeiter neu = mitarbeiterService.anlegen(daten("weg@ma-test.de"));
        neu.setAustrittsdatum(LocalDate.of(2026, 12, 2));

        assertThrows(IllegalStateException.class,
                () -> mitarbeiterService.linkErneutSenden(neu.getPersonalNr()));
        verify(mailService, times(1)).sendeEinladung(any(), any(), any());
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