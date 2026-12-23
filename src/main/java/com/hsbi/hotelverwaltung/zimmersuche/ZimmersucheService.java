// Lukas
package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.preis.Preis;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Gehört zu UC16 (SucheZimmer).
 *
 * Der Gast sucht freie Zimmer für einen Reisezeitraum. Der Service bindet
 * UC04 (VerfuegbarkeitService) und UC05 (PreisService) ein und ergänzt nur,
 * was für den Gast neu ist: Filter nach Personenzahl und Sortierung nach Preis.
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
@Service
public class ZimmersucheService {

    /** Kleinste und größte Personenzahl, die der Gast suchen kann. Mehr als 4 passen in kein Zimmer. */
    public static final int MIN_PERSONEN = 1;
    public static final int MAX_PERSONEN = 4;

    /**
     * Ein Suchergebnis: ein freies Zimmer mit seinen Preisen.
     * Nachtpreis und Gesamtpreis sind null, wenn die Hotelleitung für den
     * Zeitraum keinen Preis hinterlegt hat (UC05 E2).
     */
    public record Treffer(Zimmer zimmer, BigDecimal nachtpreis, BigDecimal gesamtpreis) {
    }

    /**
     * Eine Zimmerkategorie für Maske 2: günstigstes freies Zimmer einer Klasse und Belegungsart mit Preisen.
     * Nachtpreis und Gesamtpreis sind null, wenn kein Preis hinterlegt ist.
     */
    public record Kategorie(Zimmerklasse zimmerklasse, Belegungsart belegungsart, Zimmer zimmer, int anzahlFrei,
                            BigDecimal nachtpreis, BigDecimal gesamtpreis) {
    }

    private final VerfuegbarkeitService verfuegbarkeitService;
    private final PreisService preisService;

    public ZimmersucheService(VerfuegbarkeitService verfuegbarkeitService, PreisService preisService) {
        this.verfuegbarkeitService = verfuegbarkeitService;
        this.preisService = preisService;
    }

    /**
     * Sucht freie Zimmer (UC16, Schritte 3 bis 5).
     *
     * @param anreise      Pflichtfeld
     * @param abreise      Pflichtfeld, muss nach der Anreise liegen
     * @param personen     Pflichtfeld, zwischen 1 und 4. Es kommen nur Zimmer mit passender Belegungsart
     *                     (siehe passendeBelegungsarten).
     * @param zimmerklasse optionaler Filter (null = alle Klassen)
     * @return Treffer, günstigster Gesamtpreis zuerst. Zimmer ohne Preis stehen am Ende.
     *         Die Liste ist leer, wenn nichts passt (UC16 E1).
     * @throws IllegalArgumentException bei fehlenden oder ungültigen Eingaben
     */
    public List<Treffer> suche(LocalDate anreise, LocalDate abreise, int personen, Zimmerklasse zimmerklasse) {
        if (personen < MIN_PERSONEN || personen > MAX_PERSONEN) {
            throw new IllegalArgumentException("Bitte " + MIN_PERSONEN + " bis " + MAX_PERSONEN + " Personen angeben.");
        }

        // UC04: prüft auch Datum und Zeitraum und wirft sonst eine IllegalArgumentException.
        List<Zimmer> freie = verfuegbarkeitService.findeFreieZimmer(anreise, abreise, null, zimmerklasse);

        List<Belegungsart> passende = passendeBelegungsarten(personen);
        return freie.stream()
                .filter(zimmer -> passende.contains(zimmer.getBelegungsart()))
                .map(zimmer -> new Treffer(zimmer, nachtpreis(zimmer, anreise), gesamtpreis(zimmer, anreise, abreise)))
                // Zimmer ohne Gesamtpreis (null) ans Ende, der Rest aufsteigend nach Preis.
                .sorted(Comparator.comparing(Treffer::gesamtpreis, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * Freie Zimmer, zusammengefasst nach Belegungsart und Zimmerklasse (Maske 2 der Buchung).
     * Pro Belegungsart und Klasse kommt das günstigste freie Zimmer mit seinen Preisen.
     * Reihenfolge: zuerst die wichtigste Belegungsart (siehe passendeBelegungsarten),
     * darin Economy, Standard, Premium. Kombinationen ohne freies Zimmer fehlen.
     */
    public List<Kategorie> kategorien(LocalDate anreise, LocalDate abreise, int personen) {
        List<Treffer> treffer = suche(anreise, abreise, personen, null);
        List<Kategorie> ergebnis = new java.util.ArrayList<>();
        for (Belegungsart art : passendeBelegungsarten(personen)) {
            for (Zimmerklasse klasse : Zimmerklasse.values()) {
                List<Treffer> passend = treffer.stream()
                        .filter(t -> t.zimmer().getZimmerklasse() == klasse && t.zimmer().getBelegungsart() == art)
                        .toList();
                if (!passend.isEmpty()) {
                    Treffer erster = passend.get(0); // bereits nach Preis sortiert
                    ergebnis.add(new Kategorie(klasse, art, erster.zimmer(), passend.size(),
                            erster.nachtpreis(), erster.gesamtpreis()));
                }
            }
        }
        return ergebnis;
    }

    /**
     * Wählt das Zimmer für die gewählte Klasse und Belegungsart: das günstigste freie.
     * @throws IllegalStateException wenn in dieser Kategorie nichts mehr frei ist
     */
    public Zimmer waehleZimmer(LocalDate anreise, LocalDate abreise, int personen,
                               Zimmerklasse klasse, Belegungsart art) {
        return suche(anreise, abreise, personen, klasse).stream()
                .filter(t -> t.zimmer().getBelegungsart() == art)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "In der Kategorie " + klasse.getBezeichnung() + " ist leider nichts mehr frei."))
                .zimmer();
    }

    /**
     * Welche Belegungsarten bekommt der Gast bei dieser Personenzahl angezeigt?
     * Die erste ist die wichtigste und wird zuerst gezeigt, die zweite kann er aufklappen.
     * 1 Person: Einzelzimmer, dann Doppelzimmer. 2 Personen: Doppelzimmer, dann Familienzimmer.
     * 3 bis 4 Personen: nur Familienzimmer. Mit der Gruppe abgestimmt.
     */
    public static List<Belegungsart> passendeBelegungsarten(int personen) {
        if (personen == 1) {
            return List.of(Belegungsart.EINZEL, Belegungsart.DOPPEL);
        }
        if (personen == 2) {
            return List.of(Belegungsart.DOPPEL, Belegungsart.FAMILIE);
        }
        return List.of(Belegungsart.FAMILIE);
    }

    // Nachtpreis am Anreisetag (UC03). null, wenn kein Preis hinterlegt ist.
    private BigDecimal nachtpreis(Zimmer zimmer, LocalDate anreise) {
        Preis preis = preisService.preisAmTag(zimmer.getZimmerklasse(), zimmer.getBelegungsart(), anreise);
        return preis == null ? null : preis.getNachtpreis();
    }

    // Gesamtpreis für den Aufenthalt (UC05). null, wenn für eine Nacht der Preis fehlt.
    private BigDecimal gesamtpreis(Zimmer zimmer, LocalDate anreise, LocalDate abreise) {
        try {
            return preisService.berechnePreis(zimmer, anreise, abreise);
        } catch (IllegalArgumentException fehler) {
            return null;
        }
    }
}
