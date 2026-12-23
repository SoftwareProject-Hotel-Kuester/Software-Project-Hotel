// Fynn
package com.hsbi.hotelverwaltung.buchung;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

// UC08 BucheZimmerAlsMitarbeiter: Ein Mitarbeiter erfasst eine neue Buchung für einen Gast.
// Ablauf laut Sequenzdiagramm BucheZimmerAlsMitarbeiter.plantuml:
//   1. findeGast                (Schritt 2 bis 4, E1)
//   2. findeFreieZimmer         (Schritt 5 und 6, bindet UC04 PrüfeVerfügbarkeit ein, E2)
//   3. erstelleBuchungsvorschau (Schritt 7 und 8, bindet UC05 BerechnePreis ein)
//   4. buchungSpeichern         (Schritt 9 und 10)
// Ablauf: View → BucheZimmerAlsMitarbeiter → Services/Repositories → Datenbank.
//
// Verantwortlich: [Name eintragen]
@Service
public class BucheZimmerAlsMitarbeiter {

	private final GastService gastService;
	private final BuchungRepository buchungRepository;
	private final PreisService preisService;
	private final VerfuegbarkeitService verfuegbarkeitService;

	// Konstruktor: Spring übergibt alle vier Objekte automatisch.
	public BucheZimmerAlsMitarbeiter(GastService gastService,
									 BuchungRepository buchungRepository,
									 PreisService preisService,
									 VerfuegbarkeitService verfuegbarkeitService) {
		this.gastService = gastService;
		this.buchungRepository = buchungRepository;
		this.preisService = preisService;
		this.verfuegbarkeitService = verfuegbarkeitService;
	}

	// Schritt 3: Gast über Name, Gastnummer oder E-Mail suchen.
	// Nutzt die Gastsuche aus UC11/UC12, damit die Suche überall gleich funktioniert.
	// Bekommt: den Text aus dem Suchfeld, z. B. "Müller" oder "12".
	// Gibt zurück: die passenden Gäste. Eine leere Liste bedeutet E1:
	// Die Oberfläche bietet dann an, ein Gästeprofil anzulegen (UC11).
	// Wirft eine IllegalArgumentException mit fertiger Meldung, wenn das Suchfeld leer ist.
	public List<Gast> findeGast(String suchbegriff) {
		return gastService.sucheGaeste(suchbegriff);
	}

	// Schritt 5 und 6: Freie Zimmer zum Wunsch des Gastes suchen.
	// Die eigentliche Prüfung macht der VerfuegbarkeitService aus UC04.
	// Bekommt: Anreise, Abreise und optional Belegungsart und Zimmerklasse (null = egal).
	// Gibt zurück: die freien Zimmer. Eine leere Liste bedeutet E2: Der Mitarbeiter
	// ändert Zeitraum oder Wunsch oder bricht ab.
	public List<Zimmer> findeFreieZimmer(LocalDate anreise, LocalDate abreise,
										 Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
		return verfuegbarkeitService.findeFreieZimmer(anreise, abreise, belegungsart, zimmerklasse);
	}

	// Schritt 7 und 8: Buchung vorbereiten und Preis berechnen (UC05).
	// Die Buchung wird hier NUR erzeugt, nicht gespeichert. Bricht der Mitarbeiter ab,
	// bleibt nichts in der Datenbank zurück.
	// Bekommt: den gewählten Gast, das gewählte Zimmer, Anreise und Abreise.
	// Gibt zurück: die ungespeicherte Buchung und die Preisaufstellung für die Zusammenfassung.
	//   Die Maske zeigt den Gesamtpreis. Ist preise().preisAendertSich() true (UC05 E1),
	//   zeigt sie zusätzlich jede Nacht aus preise().naechte() mit ihrem Preis.
	// Wirft eine IllegalArgumentException mit fertiger Meldung, wenn Gast oder Zimmer fehlen,
	// der Zeitraum ungültig ist oder für eine Nacht kein Preis hinterlegt ist (UC05 E2).
	// Im letzten Fall darf nicht gebucht werden: Es gibt dann keine Vorschau zum Speichern.
	public BuchungMitPreisen erstelleBuchungsvorschau(Gast gast, Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
		if (gast == null || zimmer == null) {
			throw new IllegalArgumentException("Bitte Gast und Zimmer auswählen.");
		}
		// Zuerst den Preis berechnen: Er prüft auch den Zeitraum (UC05 Vorbedingung 2).
		Preisaufstellung preise = Preisaufstellung.berechne(preisService, zimmer, anreise, abreise);

		// Der Konstruktor setzt den Status auf "gebucht".
		// Der Gesamtpreis wird erst beim Speichern in die Buchung geschrieben (UC05 Nachbedingung).
		Buchung vorschau = new Buchung(gast, zimmer, anreise, abreise, null);
		return new BuchungMitPreisen(vorschau, preise);
	}

	// Schritt 9 und 10: Der Mitarbeiter bestätigt, die Buchung wird gespeichert.
	// - Der Gesamtpreis aus der Vorschau wird in der Buchung abgelegt. So behält die Buchung
	//   ihren Preis, auch wenn die Hotelleitung später die Preise ändert (UC03).
	//   Gespeichert wird genau der Preis, den der Mitarbeiter dem Gast genannt hat.
	// - Die Verfügbarkeit wird noch einmal geprüft: Zwischen Suche und Klick kann ein
	//   Kollege oder ein Gast im Portal dasselbe Zimmer gebucht haben (QA5).
	// Bekommt: die Vorschau aus erstelleBuchungsvorschau(...).
	// Gibt zurück: die gespeicherte Buchung. Die Buchungsnummer vergibt dabei die Datenbank.
	// Wirft eine IllegalStateException, wenn das Zimmer inzwischen nicht mehr frei ist.
	@Transactional
	public Buchung buchungSpeichern(BuchungMitPreisen vorschau) {
		if (vorschau == null || vorschau.buchung() == null || vorschau.preise() == null) {
			throw new IllegalArgumentException("Es gibt keine Buchung zum Speichern.");
		}
		Buchung buchung = vorschau.buchung();
		if (buchung.getBuchungsNr() != null) {
			throw new IllegalStateException("Buchung " + buchung.getBuchungsNr() + " ist bereits gespeichert.");
		}

		Zimmer zimmer = buchung.getZimmer();
		if (!verfuegbarkeitService.istFrei(zimmer, buchung.getAnreise(), buchung.getAbreise())) {
			throw new IllegalStateException("Zimmer " + zimmer.getZimmerNr()
					+ " ist inzwischen nicht mehr frei. Bitte erneut suchen.");
		}

		buchung.setGesamtpreis(vorschau.preise().gesamtpreis());
		return buchungRepository.save(buchung);
	}
}