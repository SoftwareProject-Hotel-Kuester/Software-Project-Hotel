// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gaesteportal.DatumUndPreisFormat;
import com.hsbi.hotelverwaltung.mail.MailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// UC10 StorniereBuchung: Eine Buchung stornieren und das Zimmer wieder freigeben.
//   Standardablauf: sucheBuchung → zeigeBuchungZurBestaetigung → storniere
//   E1 (Mitarbeiter bricht ab): Die Oberfläche ruft storniere(...) einfach nicht auf.
//   Da zeigeBuchungZurBestaetigung(...) nur liest, bleibt die Buchung unverändert.
// Das Zimmer wird automatisch frei: Stornierte Buchungen zählen bei UC04 nicht mehr.
// Der gespeicherte Gesamtpreis bleibt erhalten, damit die Buchung nachvollziehbar bleibt.
// Nach dem Speichern bekommt der Gast eine Mail, dass das Hotel storniert hat.
// Ablauf: View → StorniereBuchung → BuchungRepository → Datenbank.
//
// Verantwortlich: [Name eintragen]
@Service
public class StorniereBuchung {

	private static final Logger log = LoggerFactory.getLogger(StorniereBuchung.class);

	private final BuchungRepository buchungRepository;
	private final BuchungsSuche buchungsSuche;
	private final MailService mailService;

	// Konstruktor: Spring übergibt Repository, Buchungssuche und MailService automatisch.
	public StorniereBuchung(BuchungRepository buchungRepository, BuchungsSuche buchungsSuche,
							MailService mailService) {
		this.buchungRepository = buchungRepository;
		this.buchungsSuche = buchungsSuche;
		this.mailService = mailService;
	}

	// Schritt 3: Buchung über Buchungsnummer oder Gastname suchen.
	// Bekommt: den Text aus dem Suchfeld.
	// Gibt zurück: nur Buchungen mit Status "gebucht", denn nur die dürfen storniert werden (US03).
	public List<Buchung> sucheBuchung(String suchbegriff) {
		return buchungsSuche.suche(suchbegriff, Buchungsstatus.GEBUCHT);
	}

	// Schritt 4: Buchungsdaten zur Bestätigung anzeigen.
	// Prüft schon hier, ob storniert werden darf. So sieht der Mitarbeiter den Fehler
	// vor dem Bestätigen und nicht erst danach.
	// Bekommt: die Buchungsnummer. Gibt zurück: die Buchung für die Anzeige.
	// Wirft eine IllegalStateException, wenn die Buchung nicht "gebucht" ist.
	public Buchung zeigeBuchungZurBestaetigung(Integer buchungsNr) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		pruefeStornierbar(buchung);
		return buchung;
	}

	// Schritt 5 und 6: Der Mitarbeiter hat bestätigt, die Buchung wird storniert.
	// Die Buchung wird neu geladen, weil sie seit Schritt 4 z. B. eingecheckt worden sein kann.
	// Danach wird der Gast per Mail informiert (erst speichern, dann mailen).
	// Bekommt: die Buchungsnummer.
	// Gibt zurück: die stornierte Buchung und ob die Mail verschickt wurde.
	// Wirft eine IllegalStateException, wenn die Buchung nicht mehr "gebucht" ist. Dann keine Mail.
	@Transactional
	public Stornierung storniere(Integer buchungsNr) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		pruefeStornierbar(buchung);
		buchung.stornieren();
		// saveAndFlush: Die Änderung geht schon jetzt an die Datenbank. Scheitert das,
		// fliegt der Fehler hier und der Gast bekommt keine falsche Mail.
		Buchung storniert = buchungRepository.saveAndFlush(buchung);
		return new Stornierung(storniert, informiereGast(storniert));
	}

	// Mail an den Gast, dass das Hotel storniert hat.
	// Die MailException wird hier abgefangen und nicht weitergeworfen. Sonst würde
	// @Transactional die Stornierung zurückrollen, nur weil der Mailserver nicht erreichbar ist.
	// Gibt zurück: true, wenn die Mail rausging, sonst false.
	private boolean informiereGast(Buchung buchung) {
		Gast gast = buchung.getGast();
		try {
			mailService.sendeStornierungDurchHotel(gast.getEmail(), gast.getVorname(), buchung.getBuchungsNr(),
					buchung.getZimmer().getZimmerNr(),
					DatumUndPreisFormat.datum(buchung.getAnreise()) + " bis "
							+ DatumUndPreisFormat.datum(buchung.getAbreise()));
			return true;
		} catch (MailException fehler) {
			log.warn("Stornomail für Buchung {} konnte nicht verschickt werden.", buchung.getBuchungsNr(), fehler);
			return false;
		}
	}

	// Vorbedingung 1: Nur Buchungen mit Status "gebucht" dürfen storniert werden.
	// Eigene Prüfung vor buchung.stornieren(), damit die Meldung den aktuellen Status nennt.
	private void pruefeStornierbar(Buchung buchung) {
		if (buchung.getStatus() != Buchungsstatus.GEBUCHT) {
			throw new IllegalStateException("Buchung " + buchung.getBuchungsNr() + " hat den Status \""
					+ buchung.getStatus().getBezeichnung() + "\" und kann nicht storniert werden.");
		}
	}
}