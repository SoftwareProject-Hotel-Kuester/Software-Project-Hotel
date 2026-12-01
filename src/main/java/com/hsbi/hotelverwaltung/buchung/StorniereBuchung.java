package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// UC10 StorniereBuchung: Eine Buchung stornieren und das Zimmer wieder freigeben.
//   Standardablauf: sucheBuchung → zeigeBuchungZurBestaetigung → storniere
//   E1 (Mitarbeiter bricht ab): Die Oberfläche ruft storniere(...) einfach nicht auf.
//   Da zeigeBuchungZurBestaetigung(...) nur liest, bleibt die Buchung unverändert.
// Das Zimmer wird automatisch frei: Stornierte Buchungen zählen bei UC04 nicht mehr.
// Der gespeicherte Gesamtpreis bleibt erhalten, damit die Buchung nachvollziehbar bleibt.
// Ablauf: View → StorniereBuchung → BuchungRepository → Datenbank.
//
// Verantwortlich: [Name eintragen]
@Service
public class StorniereBuchung {

	private final BuchungRepository buchungRepository;
	private final BuchungsSuche buchungsSuche;

	// Konstruktor: Spring übergibt Repository und Buchungssuche automatisch.
	public StorniereBuchung(BuchungRepository buchungRepository, BuchungsSuche buchungsSuche) {
		this.buchungRepository = buchungRepository;
		this.buchungsSuche = buchungsSuche;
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
	// Bekommt: die Buchungsnummer.
	// Gibt zurück: die stornierte Buchung für die Erfolgsmeldung.
	// Wirft eine IllegalStateException, wenn die Buchung nicht mehr "gebucht" ist.
	@Transactional
	public Buchung storniere(Integer buchungsNr) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		pruefeStornierbar(buchung);
		buchung.stornieren();
		return buchungRepository.save(buchung);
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
