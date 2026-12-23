// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.domain.BestaetigungsToken;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.TokenZweck;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.mail.MailService;
import com.hsbi.hotelverwaltung.registrierung.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Tests für ProfilService. Gehört zu UC21 BearbeiteEigenesProfil.
// Prüft: Speichern, Schreibschutz für Name und Geburtsdatum (E2), E-Mail-Änderung mit Link (E1).
//
// Wie im GaesteportalServiceTest laufen die Tests ohne Datenbank mit Mockito-Attrappen.
class ProfilServiceTest {

    private GastService gastService;
    private TokenService tokenService;
    private MailService mailService;
    private BenutzerRepository benutzerRepository;
    private ProfilService service;
    private Gast gina;

    @BeforeEach
    void setUp() {
        gastService = mock(GastService.class);
        tokenService = mock(TokenService.class);
        mailService = mock(MailService.class);
        benutzerRepository = mock(BenutzerRepository.class);
        service = new ProfilService(gastService, tokenService, mailService, benutzerRepository,
                "http://localhost:8080");

        gina = new Gast("gina@example.com", "Gina", "Gast", LocalDate.of(1995, 3, 4));
        ReflectionTestUtils.setField(gina, "benutzerId", 5);
    }

    // Standardablauf: neue Telefonnummer, E-Mail bleibt gleich → speichern, kein Link.
    @Test
    void profilOhneEmailAenderungWirdGespeichert() {
        boolean emailGeaendert = service.profilSpeichern(gina, eingaben("Gina", "gina@example.com"));

        assertFalse(emailGeaendert);
        verify(gastService).gastprofilBearbeiten(eq(5), any(GastDaten.class));
        verifyNoInteractions(tokenService);
        verifyNoInteractions(mailService);
    }

    // E2: Den Namen darf der Gast nicht selbst ändern.
    @Test
    void nameAendernIstNichtErlaubt() {
        assertThrows(IllegalArgumentException.class,
                () -> service.profilSpeichern(gina, eingaben("Regina", "gina@example.com")));
        verify(gastService, never()).gastprofilBearbeiten(anyInt(), any(GastDaten.class));
    }

    // E1: Neue E-Mail → übrige Daten werden gespeichert, Link geht an die NEUE Adresse.
    @Test
    void neueEmailBekommtBestaetigungslink() {
        when(tokenService.erzeugen(gina, TokenZweck.EMAIL_AENDERN, "neu@example.com")).thenReturn("geheim");

        boolean emailGeaendert = service.profilSpeichern(gina, eingaben("Gina", "Neu@Example.com"));

        assertTrue(emailGeaendert);
        verify(mailService).sendeEmailAenderungsLink(eq("neu@example.com"), eq("Gina"),
                startsWith("http://localhost:8080/email-bestaetigen?token=geheim"));
    }

    // E2: Gehört die neue Adresse schon jemand anderem, wird nichts gespeichert.
    @Test
    void vergebeneEmailIstNichtErlaubt() {
        Gast anderer = new Gast("neu@example.com", "Max", "Mustermann", LocalDate.of(1990, 1, 1));
        when(gastService.findeAnderenBenutzerMitEmail(5, "neu@example.com")).thenReturn(Optional.of(anderer));

        assertThrows(IllegalArgumentException.class,
                () -> service.profilSpeichern(gina, eingaben("Gina", "neu@example.com")));
        verify(gastService, never()).gastprofilBearbeiten(anyInt(), any(GastDaten.class));
        verifyNoInteractions(mailService);
    }

    // E1 Schritt 6 und 7: Gültiger Link → neue Adresse wird übernommen.
    @Test
    void gueltigerLinkUebernimmtNeueEmail() {
        BestaetigungsToken token = new BestaetigungsToken(gina, TokenZweck.EMAIL_AENDERN, "hash",
                Instant.now().plusSeconds(60), "neu@example.com");
        when(tokenService.einloesenToken("geheim", TokenZweck.EMAIL_AENDERN)).thenReturn(Optional.of(token));
        when(benutzerRepository.findByEmailIgnoreCase("neu@example.com")).thenReturn(Optional.empty());

        assertEquals(Optional.of("neu@example.com"), service.emailAenderungBestaetigen("geheim"));
        assertEquals("neu@example.com", gina.getEmail());
        verify(benutzerRepository).save(gina);
    }

    // E1: Ungültiger oder abgelaufener Link → nichts passiert.
    @Test
    void ungueltigerLinkAendertNichts() {
        when(tokenService.einloesenToken("falsch", TokenZweck.EMAIL_AENDERN)).thenReturn(Optional.empty());

        assertTrue(service.emailAenderungBestaetigen("falsch").isEmpty());
        assertEquals("gina@example.com", gina.getEmail());
        verify(benutzerRepository, never()).save(any());
    }

    // Hilfsmethode: Formulareingaben von Gina mit neuer Telefonnummer.
    private GastDaten eingaben(String vorname, String email) {
        return new GastDaten(vorname, "Gast", LocalDate.of(1995, 3, 4), email, "0521 999999",
                "Hauptstraße", "1", "33602", "Bielefeld", "Deutschland", "ruhiges Zimmer");
    }
}
