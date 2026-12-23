// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// UC09 ÄndereBuchung: Zeitraum, Zimmerkategorie (Belegungsart, Klasse) oder Zimmer einer
// bestehenden Buchung ändern.
//   Standardablauf: sucheBuchung → ladeBuchung → findeFreieZimmer → berechnePreis → aendereBuchung
//   E1 (Zimmer belegt): aendereBuchung meldet einen Fehler, findeFreieZimmer zeigt Alternativen
//   E2 (Zimmerwechsel wegen Defekt): findeErsatzzimmerWegenDefekt → wechsleZimmerWegenDefekt
// Ablauf: View → AendereBuchung → Services/Repositories → Datenbank.
//
// Verantwortlich: [Name eintragen]
@Service
public class AendereBuchung {

	private final BuchungRepository buchungRepository;
	private final ZimmerRepository zimmerRepository;
	private final PreisService preisService;
	private final VerfuegbarkeitService verfuegbarkeitService;
	private final BuchungsSuche buchungsSuche;

	// Konstruktor: Spring übergibt Repositories und Services automatisch.
	public AendereBuchung(BuchungRepository buchungRepository,
						  ZimmerRepository zimmerRepository,
						  PreisService preisService,
						  VerfuegbarkeitService verfuegbarkeitService,
						  BuchungsSuche buchungsSuche) {
		this.buchungRepository = buchungRepository;
		this.zimmerRepository = zimmerRepository;
		this.preisService = preisService;
		this.verfuegbarkeitService = verfuegbarkeitService;
		this.buchungsSuche = buchungsSuche;
	}

	// Schritt 3: Buchung über Buchungsnummer oder Gastname suchen.
	// Bekommt: den Text aus dem Suchfeld.
	// Gibt zurück: Buchungen mit Status "gebucht" oder "eingecheckt".
	//   Zeitraum und Zimmer ändern geht nur bei "gebucht" (darfGeaendertWerden).
	//   Eingecheckte Buchungen werden für E2 (Zimmerwechsel wegen Defekt) gebraucht.
	public List<Buchung> sucheBuchung(String suchbegriff) {
		return buchungsSuche.suche(suchbegriff, Buchungsstatus.GEBUCHT, Buchungsstatus.EINGECHECKT);
	}

	// Darf der Mitarbeiter Zeitraum und Zimmer ändern (Vorbedingung 1)?
	// Bekommt: die Buchung. Gibt zurück: true, wenn sie den Status "gebucht" hat.
	public boolean darfGeaendertWerden(Buchung buchung) {
		return buchung.getStatus() == Buchungsstatus.GEBUCHT;
	}

	// Ist ein Zimmerwechsel wegen Defekt möglich (E2)?
	// Bekommt: die Buchung. Gibt zurück: true, wenn ihr Zimmer gesperrt ist und sie
	// "gebucht" oder "eingecheckt" ist.
	public boolean darfWegenDefektWechseln(Buchung buchung) {
		Buchungsstatus status = buchung.getStatus();
		return buchung.getZimmer().istGesperrt()
				&& (status == Buchungsstatus.GEBUCHT || status == Buchungsstatus.EINGECHECKT);
	}

	// Schritt 4: Die ausgewählte Buchung laden, um sie in der Eingabemaske anzuzeigen.
	// Bekommt: die Buchungsnummer. Gibt zurück: die Buchung.
	public Buchung ladeBuchung(Integer buchungsNr) {
		return buchungsSuche.lade(buchungsNr);
	}

	// Schritt 5 bis 7: Änderung prüfen, Preis neu berechnen und speichern.
	// Bekommt: Buchungsnummer, das gewünschte Zimmer (null = bisheriges Zimmer behalten),
	//          neue Anreise und neue Abreise.
	// Gibt zurück: die geänderte Buchung mit der Preisaufstellung für die Meldung.
	//   Ändert sich der Nachtpreis im Zeitraum, zeigt die Maske jede Nacht einzeln (UC05 E1).
	// Wirft
	// - eine IllegalStateException, wenn die Buchung nicht "gebucht" ist oder das Zimmer
	//   im neuen Zeitraum belegt ist (E1). Die Oberfläche ruft dann findeFreieZimmer(...) auf.
	// - eine IllegalArgumentException, wenn der Zeitraum ungültig ist oder kein Preis
	//   hinterlegt ist (UC05 E2). Die Buchung bleibt dann unverändert.
	@Transactional
	public BuchungMitPreisen aendereBuchung(Integer buchungsNr, Zimmer neuesZimmer,
											LocalDate neueAnreise, LocalDate neueAbreise) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);

		// Vorbedingung 1: Nur Buchungen mit Status "gebucht" dürfen geändert werden.
		// Zuerst prüfen, damit der Mitarbeiter die richtige Fehlermeldung sieht.
		if (!darfGeaendertWerden(buchung)) {
			throw new IllegalStateException("Buchung " + buchungsNr + " hat den Status \""
					+ buchung.getStatus().getBezeichnung() + "\" und kann nicht geändert werden.");
		}
		pruefeZeitraum(neueAnreise, neueAbreise);

		Zimmer zielZimmer = (neuesZimmer != null) ? neuesZimmer : buchung.getZimmer();

		// Schritt 6: Ist das Zimmer im neuen Zeitraum frei?
		if (!istFreiFuerDieseBuchung(zielZimmer, neueAnreise, neueAbreise, buchung)) {
			throw new IllegalStateException("Zimmer " + zielZimmer.getZimmerNr()
					+ " ist im neuen Zeitraum nicht frei.");
		}

		// Schritt 7: Preis neu berechnen (UC05). Das passiert VOR der Änderung:
		// Fehlt ein Preis (UC05 E2), bricht die Methode ab und die Buchung bleibt unverändert.
		Preisaufstellung preise = Preisaufstellung.berechne(preisService, zielZimmer, neueAnreise, neueAbreise);

		// Ändern und speichern. Der neue Gesamtpreis wird in der Buchung abgelegt (UC03).
		buchung.setAnreise(neueAnreise);
		buchung.setAbreise(neueAbreise);
		buchung.setZimmer(zielZimmer);
		buchung.setGesamtpreis(preise.gesamtpreis());
		return new BuchungMitPreisen(buchungRepository.save(buchung), preise);
	}

	// Schritt 6: Freie Zimmer für den neuen Zeitraum und die gewünschte Kategorie suchen (PrüfeVerfügbarkeit).
	// Belegungsart und Klasse dürfen sich ändern, z. B. von Einzel- zu Doppelzimmer
	// oder von Premium zu Economy. Der Preis wird dann nach der neuen Kategorie berechnet.
	// Das eigene Zimmer der Buchung steht oben, wenn es zur Kategorie passt und im
	// neuen Zeitraum frei ist (die Buchung blockiert sich dabei nicht selbst).
	// Bekommt: Buchungsnummer, neuen Zeitraum, Belegungsart und Klasse (null = alle).
	// Gibt zurück: die freien Zimmer (leer, wenn keins frei ist: E1).
	public List<Zimmer> findeFreieZimmer(Integer buchungsNr, LocalDate anreise, LocalDate abreise,
										 Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		List<Zimmer> freie = new ArrayList<>(
				verfuegbarkeitService.findeFreieZimmer(anreise, abreise, belegungsart, zimmerklasse));

		Zimmer eigenes = buchung.getZimmer();
		freie.removeIf(zimmer -> zimmer.getZimmerNr() == eigenes.getZimmerNr());
		boolean passtZurKategorie = (belegungsart == null || eigenes.getBelegungsart() == belegungsart)
				&& (zimmerklasse == null || eigenes.getZimmerklasse() == zimmerklasse);
		if (passtZurKategorie && istFreiFuerDieseBuchung(eigenes, anreise, abreise, buchung)) {
			freie.addFirst(eigenes);
		}
		return freie;
	}

	// Schritt 8: Preis für ein Zimmer und einen Zeitraum berechnen, OHNE zu speichern (BerechnePreis).
	// Die Maske zeigt damit alten und neuen Gesamtpreis, bevor der Mitarbeiter bestätigt.
	// Bekommt: das Zimmer und den Zeitraum.
	// Gibt zurück: die Preisaufstellung.
	// Wirft eine IllegalArgumentException, wenn kein Preis hinterlegt ist (UC05 E2).
	public Preisaufstellung berechnePreis(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
		pruefeZeitraum(anreise, abreise);
		return Preisaufstellung.berechne(preisService, zimmer, anreise, abreise);
	}

	// E2 Schritt 6: Ersatzzimmer für den restlichen Aufenthalt suchen, wenn das Zimmer defekt ist.
	// Angeboten werden freie, nicht gesperrte Zimmer derselben Belegungsart (gleich viele Betten).
	// Ist der Gast schon eingecheckt, muss das Ersatzzimmer sofort bezugsfertig sein:
	// gereinigt und nicht belegt.
	// Bekommt: Buchungsnummer und das heutige Datum (für Tests übergeben, wie im GaesteportalService).
	// Gibt zurück: die möglichen Ersatzzimmer.
	public List<Zimmer> findeErsatzzimmerWegenDefekt(Integer buchungsNr, LocalDate heute) {
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		LocalDate beginn = restBeginn(buchung, heute);
		boolean eingecheckt = buchung.getStatus() == Buchungsstatus.EINGECHECKT;

		List<Zimmer> ersatz = new ArrayList<>(verfuegbarkeitService.findeFreieZimmer(
				beginn, buchung.getAbreise(), buchung.getZimmer().getBelegungsart(), null));
		if (eingecheckt) {
			ersatz.removeIf(zimmer -> !istBezugsfertig(zimmer));
		}
		return ersatz;
	}

	// E2 Schritt 7 bis 10: Der Buchung das Ersatzzimmer zuordnen.
	// - Der Buchungsstatus ("gebucht" oder "eingecheckt") bleibt erhalten (Schritt 8).
	// - Ist der Gast eingecheckt, wird das Ersatzzimmer belegt und bekommt laut Bericht
	//   den Reinigungsstatus "zu reinigen", damit es in die tägliche Reinigung kommt (Schritt 9).
	// - Das bisherige Zimmer bleibt gesperrt (Schritt 9).
	// - Der gespeicherte Gesamtpreis bleibt gleich: Der Gast hat den Defekt nicht verursacht.
	// Bekommt: Buchungsnummer, das gewählte Ersatzzimmer und das heutige Datum.
	// Gibt zurück: die geänderte Buchung.
	@Transactional
	public Buchung wechsleZimmerWegenDefekt(Integer buchungsNr, Zimmer ersatzzimmer, LocalDate heute) {
		if (ersatzzimmer == null) {
			throw new IllegalArgumentException("Bitte ein Ersatzzimmer auswählen.");
		}
		Buchung buchung = buchungsSuche.lade(buchungsNr);
		Buchungsstatus status = buchung.getStatus();

		// Vorbedingungen prüfen
		if (status != Buchungsstatus.GEBUCHT && status != Buchungsstatus.EINGECHECKT) {
			throw new IllegalStateException("Buchung " + buchungsNr + " hat den Status \""
					+ status.getBezeichnung() + "\" und kann nicht umgebucht werden.");
		}
		if (!buchung.getZimmer().istGesperrt()) {
			throw new IllegalStateException("Zimmer " + buchung.getZimmer().getZimmerNr()
					+ " ist nicht gesperrt. Bitte zuerst den Defekt erfassen (Zimmer sperren).");
		}

		// Das Zimmer aus der Oberfläche kann veraltet sein. Den aktuellen Stand neu laden,
		// damit Reinigungs- und Belegungsstatus stimmen.
		Zimmer neuesZimmer = zimmerRepository.findById(ersatzzimmer.getZimmerNr())
				.orElseThrow(() -> new IllegalArgumentException(
						"Zimmer " + ersatzzimmer.getZimmerNr() + " gibt es nicht mehr."));

		// Schritt 8: Verfügbarkeit noch einmal prüfen, falls das Zimmer inzwischen vergeben ist
		LocalDate beginn = restBeginn(buchung, heute);
		if (!verfuegbarkeitService.istFrei(neuesZimmer, beginn, buchung.getAbreise())) {
			throw new IllegalStateException("Zimmer " + neuesZimmer.getZimmerNr() + " ist nicht mehr frei.");
		}

		buchung.setZimmer(neuesZimmer);

		// Schritt 9: Eingecheckter Gast zieht sofort um
		if (status == Buchungsstatus.EINGECHECKT) {
			neuesZimmer.einchecken();  // prüft: gereinigt, nicht gesperrt, nicht belegt
			neuesZimmer.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
			zimmerRepository.save(neuesZimmer);
		}

		return buchungRepository.save(buchung);
	}

	// Prüft, ob ein Zimmer für diese Buchung im Zeitraum frei ist.
	// Ein anderes Zimmer prüft der VerfuegbarkeitService aus UC04.
	// Beim eigenen Zimmer würde die Buchung sich dort aber selbst blockieren,
	// z. B. beim Verlängern. Deshalb werden nur die ANDEREN Buchungen dieses Zimmers geprüft.
	private boolean istFreiFuerDieseBuchung(Zimmer zimmer, LocalDate anreise, LocalDate abreise, Buchung buchung) {
		if (zimmer.getZimmerNr() != buchung.getZimmer().getZimmerNr()) {
			return verfuegbarkeitService.istFrei(zimmer, anreise, abreise);
		}
		if (zimmer.istGesperrt()) {
			return false;
		}
		// Nur die Buchungen dieses Zimmers laden, nicht alle Buchungen des Hotels.
		for (Buchung andere : buchungRepository.findByZimmer(zimmer)) {
			boolean istDieselbe = andere.getBuchungsNr().equals(buchung.getBuchungsNr());
			boolean belegtZimmer = VerfuegbarkeitService.BELEGENDE_STATUS.contains(andere.getStatus());
			boolean ueberschneidung = andere.getAnreise().isBefore(abreise) && andere.getAbreise().isAfter(anreise);

			if (!istDieselbe && belegtZimmer && ueberschneidung) {
				return false;
			}
		}
		return true;
	}

	// Prüft den neuen Zeitraum, bevor Verfügbarkeit und Preis berechnet werden.
	// Wirft eine IllegalArgumentException mit Meldung für die Oberfläche.
	private void pruefeZeitraum(LocalDate anreise, LocalDate abreise) {
		if (anreise == null || abreise == null) {
			throw new IllegalArgumentException("Bitte Anreise und Abreise angeben.");
		}
		if (!abreise.isAfter(anreise)) {
			throw new IllegalArgumentException("Die Abreise muss nach der Anreise liegen.");
		}
	}

	// Beginn des restlichen Aufenthalts: heute, wenn er schon läuft, sonst die Anreise.
	// Wirft eine IllegalStateException, wenn der Aufenthalt schon vorbei ist.
	private LocalDate restBeginn(Buchung buchung, LocalDate heute) {
		LocalDate beginn = heute.isAfter(buchung.getAnreise()) ? heute : buchung.getAnreise();
		if (!buchung.getAbreise().isAfter(beginn)) {
			throw new IllegalStateException("Der Aufenthalt von Buchung " + buchung.getBuchungsNr() + " ist bereits beendet.");
		}
		return beginn;
	}

	// Ein Zimmer ist bezugsfertig, wenn es gereinigt und nicht belegt ist (wie beim Check-in, UC22).
	private boolean istBezugsfertig(Zimmer zimmer) {
		return zimmer.getReinigungsstatus() == Reinigungsstatus.GEREINIGT && !zimmer.istBelegt();
	}
}