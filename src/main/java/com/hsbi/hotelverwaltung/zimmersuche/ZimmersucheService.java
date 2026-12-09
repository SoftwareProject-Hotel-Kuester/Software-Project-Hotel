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
 */
@Service
public class ZimmersucheService {

    /** Kleinste und größte Personenzahl, die der Gast suchen kann. */
    public static final int MIN_PERSONEN = 1;
    public static final int MAX_PERSONEN = 6;

    /**
     * Ein Suchergebnis: ein freies Zimmer mit seinen Preisen.
     * Nachtpreis und Gesamtpreis sind null, wenn die Hotelleitung für den
     * Zeitraum keinen Preis hinterlegt hat (UC05 E2).
     */
    public record Treffer(Zimmer zimmer, BigDecimal nachtpreis, BigDecimal gesamtpreis) {
    }

    /**
     * Eine Zimmerkategorie für Maske 2: günstigstes freies Zimmer der Klasse mit Preisen.
     * Nachtpreis und Gesamtpreis sind null, wenn kein Preis hinterlegt ist.
     */
    public record Kategorie(Zimmerklasse zimmerklasse, Zimmer zimmer, int anzahlFrei,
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
     * @param personen     Pflichtfeld, zwischen 1 und 6. Es kommen nur Zimmer, in denen so viele Personen schlafen können.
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

        return freie.stream()
                .filter(zimmer -> maxPersonen(zimmer.getBelegungsart()) >= personen)
                .map(zimmer -> new Treffer(zimmer, nachtpreis(zimmer, anreise), gesamtpreis(zimmer, anreise, abreise)))
                // Zimmer ohne Gesamtpreis (null) ans Ende, der Rest aufsteigend nach Preis.
                .sorted(Comparator.comparing(Treffer::gesamtpreis, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * Freie Zimmer, zusammengefasst nach Zimmerklasse (Maske 2 der Buchung).
     * Pro Klasse kommt das günstigste passende Zimmer mit seinen Preisen.
     * Klassen ohne freies Zimmer fehlen. Reihenfolge: Economy, Standard, Premium.
     */
    public List<Kategorie> kategorien(LocalDate anreise, LocalDate abreise, int personen) {
        List<Treffer> treffer = suche(anreise, abreise, personen, null);
        List<Kategorie> ergebnis = new java.util.ArrayList<>();
        for (Zimmerklasse klasse : Zimmerklasse.values()) {
            List<Treffer> derKlasse = treffer.stream()
                    .filter(t -> t.zimmer().getZimmerklasse() == klasse).toList();
            if (!derKlasse.isEmpty()) {
                Treffer erster = derKlasse.get(0); // bereits nach Preis sortiert
                ergebnis.add(new Kategorie(klasse, erster.zimmer(), derKlasse.size(),
                        erster.nachtpreis(), erster.gesamtpreis()));
            }
        }
        return ergebnis;
    }

    /**
     * Wählt das Zimmer für die gewählte Klasse: das günstigste freie, das zur Personenzahl passt.
     * @throws IllegalStateException wenn in der Klasse nichts mehr frei ist
     */
    public Zimmer waehleZimmer(LocalDate anreise, LocalDate abreise, int personen, Zimmerklasse klasse) {
        return suche(anreise, abreise, personen, klasse).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "In der Kategorie " + klasse.getBezeichnung() + " ist leider nichts mehr frei."))
                .zimmer();
    }

    /**
     * Wie viele Personen passen in ein Zimmer dieser Belegungsart?
     * Das Domänenmodell speichert keine Bettenzahl, deshalb leiten wir sie
     * aus der Belegungsart ab (mit der Gruppe abgestimmt: 3 bis 6 Personen passen nur in ein Familienzimmer).
     */
    static int maxPersonen(Belegungsart belegungsart) {
        return switch (belegungsart) {
            case EINZEL -> 1;
            case DOPPEL -> 2;
            case FAMILIE -> MAX_PERSONEN;
        };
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
