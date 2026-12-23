// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.BuchungRepository;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.kosten.Kostenposten;
import com.hsbi.hotelverwaltung.kosten.KostenpostenRepository;
import com.hsbi.hotelverwaltung.statistik.Statistik.Einheit;
import com.hsbi.hotelverwaltung.statistik.Statistik.Spalte;
import com.hsbi.hotelverwaltung.statistik.Statistik.Zeile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Autor: DogaHSBI (Lukas Pohlmann)
// Berechnet die Kennzahlen aus Buchungen und gespeicherten Kosten. Gehört zu UC31 ZeigeStatistik.
// Ablauf: StatistikView → StatistikService → Repositories → Datenbank.
//
// Regeln:
// - Es zählen Buchungen mit Status gebucht, eingecheckt und ausgecheckt, stornierte nicht.
// - Eine Nacht wird nach ihrem Datum benannt (wie in UC05 und UC33).
// - Ragt eine Buchung oder ein Kostenposten über den Zeitraum hinaus, zählt der Betrag
//   anteilig nach Nächten.
// - Bis 31 Nächte gibt es eine Zeile pro Tag, darüber eine Zeile pro Monat.
//
// @Transactional(readOnly = true): Während der Berechnung bleibt die Datenbankverbindung offen,
// so können Zimmer und Gast einer Buchung nachgeladen werden. Geändert wird nichts.
@Service
@Transactional(readOnly = true)
public class StatistikService {

    private static final List<Buchungsstatus> BELEGENDE_STATUS =
            List.of(Buchungsstatus.GEBUCHT, Buchungsstatus.EINGECHECKT, Buchungsstatus.AUSGECHECKT);

    private static final int MAX_TAGE_FUER_TAGESANSICHT = 31;
    private static final int MAX_JAHRE = 5;

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.GERMANY);

    // Ein Abschnitt der Auswertung (ein Tag oder ein Monat), beide Grenzen zählen mit.
    private record Abschnitt(String name, LocalDate von, LocalDate bis) {
    }

    private final BuchungRepository buchungRepository;
    private final ZimmerRepository zimmerRepository;
    private final KostenpostenRepository kostenpostenRepository;

    public StatistikService(BuchungRepository buchungRepository, ZimmerRepository zimmerRepository,
                            KostenpostenRepository kostenpostenRepository) {
        this.buchungRepository = buchungRepository;
        this.zimmerRepository = zimmerRepository;
        this.kostenpostenRepository = kostenpostenRepository;
    }

    // Erstellt eine Auswertung (UC31, Schritte 3 bis 5).
    // Bekommt: Art, erste und letzte Nacht, optional die Zimmerklasse (null = alle).
    // Gibt zurück: die Statistik. Ist hatDaten() false, liegen keine Daten vor (E1).
    // Wirft eine IllegalArgumentException bei fehlenden oder ungültigen Eingaben.
    public Statistik erstelle(Statistikart art, LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        pruefeEingaben(art, von, bis);
        return switch (art) {
            case GAESTE -> gaestezahlen(von, bis, klasse);
            case AUSLASTUNG -> auslastung(von, bis, klasse);
            case UMSATZ -> umsatz(von, bis, klasse);
            case KOSTEN -> kosten(von, bis, klasse);
        };
    }

    // E1: Sagt, für welchen Zeitraum es überhaupt Daten gibt, damit die Hotelleitung
    // einen passenden Zeitraum wählen kann.
    public String vorschlagBeiLeeremZeitraum(Statistikart art, Zimmerklasse klasse) {
        LocalDate erste = null;
        LocalDate letzte = null;
        if (art == Statistikart.KOSTEN) {
            for (Kostenposten posten : kostenpostenRepository.findAll()) {
                if (klasse == null || posten.getZimmerklasse() == klasse) {
                    erste = frueher(erste, posten.getZeitraumVon());
                    letzte = spaeter(letzte, posten.getZeitraumBis());
                }
            }
        } else {
            for (Buchung buchung : buchungRepository.findAll()) {
                if (BELEGENDE_STATUS.contains(buchung.getStatus())
                        && (klasse == null || buchung.getZimmer().getZimmerklasse() == klasse)) {
                    erste = frueher(erste, buchung.getAnreise());
                    letzte = spaeter(letzte, buchung.getAbreise().minusDays(1));
                }
            }
        }

        if (erste == null) {
            return art == Statistikart.KOSTEN
                    ? "Es gibt noch keine gespeicherten Kosten. Kosten werden unter \"Kosten\" erfasst."
                    : "Es gibt noch keine Buchungen.";
        }
        String was = art == Statistikart.KOSTEN ? "gespeicherte Kosten" : "Buchungen";
        return "Bitte einen anderen Zeitraum wählen. Daten (" + was + ") gibt es vom "
                + erste.format(TAG) + " bis " + letzte.format(TAG) + ".";
    }

    // Gästezahlen: Anreisen und verschiedene Gäste, die mindestens eine Nacht da waren.
    private Statistik gaestezahlen(LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        List<Buchung> buchungen = buchungen(von, bis, klasse);
        List<Zeile> zeilen = new ArrayList<>();
        for (Abschnitt abschnitt : abschnitte(von, bis)) {
            zeilen.add(gaesteZeile(abschnitt, buchungen));
        }
        // Die Gesamtzeile wird neu gezählt: Wer an zwei Tagen da ist, ist trotzdem nur ein Gast.
        Zeile gesamt = gaesteZeile(new Abschnitt("Gesamt", von, bis), buchungen);

        return new Statistik(Statistikart.GAESTE, von, bis, klasse,
                List.of(new Spalte("Anreisen", Einheit.ANZAHL), new Spalte("Gäste", Einheit.ANZAHL)),
                zeilen, gesamt, !buchungen.isEmpty(),
                List.of("Gäste = verschiedene buchende Gäste. Mitreisende werden nicht gespeichert."));
    }

    private Zeile gaesteZeile(Abschnitt abschnitt, List<Buchung> buchungen) {
        int anreisen = 0;
        Set<Gast> gaeste = new HashSet<>();
        for (Buchung buchung : buchungen) {
            if (naechteImAbschnitt(buchung, abschnitt) > 0) {
                gaeste.add(buchung.getGast());
            }
            if (!buchung.getAnreise().isBefore(abschnitt.von()) && !buchung.getAnreise().isAfter(abschnitt.bis())) {
                anreisen++;
            }
        }
        return new Zeile(abschnitt.name(), List.of(zahl(anreisen), zahl(gaeste.size())));
    }

    // Auslastung: Anteil der belegten an den verfügbaren Zimmernächten (UC31, Schritt 4).
    private Statistik auslastung(LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        List<Buchung> buchungen = buchungen(von, bis, klasse);
        long anzahlZimmer = zimmerRepository.findAll().stream()
                .filter(zimmer -> klasse == null || zimmer.getZimmerklasse() == klasse)
                .count();

        List<Zeile> zeilen = new ArrayList<>();
        for (Abschnitt abschnitt : abschnitte(von, bis)) {
            zeilen.add(auslastungsZeile(abschnitt, buchungen, anzahlZimmer));
        }
        Zeile gesamt = auslastungsZeile(new Abschnitt("Gesamt", von, bis), buchungen, anzahlZimmer);

        return new Statistik(Statistikart.AUSLASTUNG, von, bis, klasse,
                List.of(new Spalte("Belegte Nächte", Einheit.ANZAHL),
                        new Spalte("Verfügbare Nächte", Einheit.ANZAHL),
                        new Spalte("Auslastung", Einheit.PROZENT)),
                zeilen, gesamt, !buchungen.isEmpty(),
                List.of("Verfügbare Nächte = heutige Anzahl Zimmer × Nächte, gesperrte Zimmer zählen mit."));
    }

    private Zeile auslastungsZeile(Abschnitt abschnitt, List<Buchung> buchungen, long anzahlZimmer) {
        long belegt = 0;
        for (Buchung buchung : buchungen) {
            belegt += naechteImAbschnitt(buchung, abschnitt);
        }
        long verfuegbar = anzahlZimmer * naechte(abschnitt.von(), abschnitt.bis());
        BigDecimal prozent = verfuegbar == 0
                ? BigDecimal.ZERO
                : zahl(belegt * 100).divide(zahl(verfuegbar), 1, RoundingMode.HALF_UP);
        return new Zeile(abschnitt.name(), List.of(zahl(belegt), zahl(verfuegbar), prozent));
    }

    // Umsatz: Gesamtpreise der Buchungen, auf die Nächte im Zeitraum verteilt.
    private Statistik umsatz(LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        List<Buchung> buchungen = buchungen(von, bis, klasse);
        List<Zeile> zeilen = new ArrayList<>();
        for (Abschnitt abschnitt : abschnitte(von, bis)) {
            zeilen.add(umsatzZeile(abschnitt, buchungen));
        }
        Zeile gesamt = umsatzZeile(new Abschnitt("Gesamt", von, bis), buchungen);

        return new Statistik(Statistikart.UMSATZ, von, bis, klasse,
                List.of(new Spalte("Belegte Nächte", Einheit.ANZAHL), new Spalte("Umsatz", Einheit.EURO)),
                zeilen, gesamt, !buchungen.isEmpty(),
                List.of("Der Gesamtpreis einer Buchung wird gleichmäßig auf ihre Nächte verteilt. "
                        + "Künftige Buchungen zählen mit."));
    }

    private Zeile umsatzZeile(Abschnitt abschnitt, List<Buchung> buchungen) {
        long belegt = 0;
        BigDecimal umsatz = BigDecimal.ZERO.setScale(2);
        for (Buchung buchung : buchungen) {
            belegt += naechteImAbschnitt(buchung, abschnitt);
            umsatz = umsatz.add(anteil(buchung.getGesamtpreis(),
                    buchung.getAnreise(), buchung.getAbreise().minusDays(1), abschnitt));
        }
        return new Zeile(abschnitt.name(), List.of(zahl(belegt), umsatz));
    }

    // Kosten: die in UC33 gespeicherten Kostenposten, je Zimmerklasse und gesamt.
    private Statistik kosten(LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        List<Kostenposten> posten = kostenpostenRepository.findAll().stream()
                .filter(einPosten -> klasse == null || einPosten.getZimmerklasse() == klasse)
                .filter(einPosten -> !einPosten.getZeitraumVon().isAfter(bis)
                        && !einPosten.getZeitraumBis().isBefore(von))
                .toList();

        List<Spalte> spalten = new ArrayList<>();
        if (klasse == null) {
            for (Zimmerklasse eineKlasse : Zimmerklasse.values()) {
                spalten.add(new Spalte(eineKlasse.getBezeichnung(), Einheit.EURO));
            }
            spalten.add(new Spalte("Kosten gesamt", Einheit.EURO));
        } else {
            spalten.add(new Spalte("Kosten", Einheit.EURO));
        }

        List<Zeile> zeilen = new ArrayList<>();
        for (Abschnitt abschnitt : abschnitte(von, bis)) {
            zeilen.add(kostenZeile(abschnitt, posten, klasse));
        }
        Abschnitt zeitraum = new Abschnitt("Gesamt", von, bis);

        return new Statistik(Statistikart.KOSTEN, von, bis, klasse, spalten, zeilen,
                kostenZeile(zeitraum, posten, klasse), !posten.isEmpty(), kostenHinweise(zeitraum, posten));
    }

    private Zeile kostenZeile(Abschnitt abschnitt, List<Kostenposten> posten, Zimmerklasse filter) {
        List<BigDecimal> werte = new ArrayList<>();
        BigDecimal summe = BigDecimal.ZERO.setScale(2);
        for (Zimmerklasse klasse : Zimmerklasse.values()) {
            if (filter != null && klasse != filter) {
                continue;
            }
            BigDecimal betrag = BigDecimal.ZERO.setScale(2);
            for (Kostenposten einPosten : posten) {
                if (einPosten.getZimmerklasse() == klasse) {
                    betrag = betrag.add(anteil(einPosten.getBetrag(),
                            einPosten.getZeitraumVon(), einPosten.getZeitraumBis(), abschnitt));
                }
            }
            werte.add(betrag);
            summe = summe.add(betrag);
        }
        if (filter == null) {
            werte.add(summe);
        }
        return new Zeile(abschnitt.name(), werte);
    }

    // Sagt dazu, wenn Kosten nur anteilig gerechnet sind oder für manche Nächte fehlen.
    private List<String> kostenHinweise(Abschnitt zeitraum, List<Kostenposten> posten) {
        List<String> hinweise = new ArrayList<>();
        boolean ragtHinaus = posten.stream().anyMatch(einPosten ->
                einPosten.getZeitraumVon().isBefore(zeitraum.von())
                        || einPosten.getZeitraumBis().isAfter(zeitraum.bis()));
        if (ragtHinaus) {
            hinweise.add("Gespeicherte Kosten reichen über den Zeitraum hinaus und sind anteilig nach Nächten gerechnet.");
        }

        long alle = naechte(zeitraum.von(), zeitraum.bis());
        long abgedeckt = zeitraum.von().datesUntil(zeitraum.bis().plusDays(1))
                .filter(nacht -> posten.stream().anyMatch(einPosten ->
                        !nacht.isBefore(einPosten.getZeitraumVon()) && !nacht.isAfter(einPosten.getZeitraumBis())))
                .count();
        if (abgedeckt < alle) {
            hinweise.add("Nur für " + abgedeckt + " von " + alle + " Nächten sind Kosten gespeichert.");
        }
        return hinweise;
    }

    // Alle gültigen Buchungen mit mindestens einer Nacht im Zeitraum, optional nur eine Zimmerklasse.
    private List<Buchung> buchungen(LocalDate von, LocalDate bis, Zimmerklasse klasse) {
        // Die Abfrage erwartet ein Ende, das nicht mehr mitzählt, deshalb bis + 1 Tag.
        return buchungRepository.findUeberschneidende(von, bis.plusDays(1), BELEGENDE_STATUS).stream()
                .filter(buchung -> klasse == null || buchung.getZimmer().getZimmerklasse() == klasse)
                .toList();
    }

    // Teilt den Zeitraum in Tage oder (bei langen Zeiträumen) in Monate.
    private List<Abschnitt> abschnitte(LocalDate von, LocalDate bis) {
        List<Abschnitt> abschnitte = new ArrayList<>();
        if (naechte(von, bis) <= MAX_TAGE_FUER_TAGESANSICHT) {
            for (LocalDate tag = von; !tag.isAfter(bis); tag = tag.plusDays(1)) {
                abschnitte.add(new Abschnitt(tag.format(TAG), tag, tag));
            }
            return abschnitte;
        }
        for (YearMonth monat = YearMonth.from(von); !monat.isAfter(YearMonth.from(bis)); monat = monat.plusMonths(1)) {
            // Der erste und letzte Monat werden auf den Zeitraum zugeschnitten.
            abschnitte.add(new Abschnitt(monat.format(MONAT),
                    spaeter(monat.atDay(1), von), frueher(monat.atEndOfMonth(), bis)));
        }
        return abschnitte;
    }

    private long naechteImAbschnitt(Buchung buchung, Abschnitt abschnitt) {
        LocalDate erste = spaeter(buchung.getAnreise(), abschnitt.von());
        LocalDate letzte = frueher(buchung.getAbreise().minusDays(1), abschnitt.bis());
        return erste.isAfter(letzte) ? 0 : naechte(erste, letzte);
    }

    // Der Teil eines Betrags, der auf die Nächte im Abschnitt entfällt.
    // Gerechnet wird mit "Summe bis zur Nacht", so gehen durch das Runden keine Cents verloren:
    // 100 € auf 3 Nächte = 33,33 + 33,34 + 33,33.
    private BigDecimal anteil(BigDecimal betrag, LocalDate ersteNacht, LocalDate letzteNacht, Abschnitt abschnitt) {
        LocalDate von = spaeter(ersteNacht, abschnitt.von());
        LocalDate bis = frueher(letzteNacht, abschnitt.bis());
        if (von.isAfter(bis)) {
            return BigDecimal.ZERO;
        }
        long alle = naechte(ersteNacht, letzteNacht);
        long davor = ChronoUnit.DAYS.between(ersteNacht, von);
        long bisEnde = davor + naechte(von, bis);
        return summeBis(betrag, bisEnde, alle).subtract(summeBis(betrag, davor, alle));
    }

    private BigDecimal summeBis(BigDecimal betrag, long naechte, long alle) {
        return betrag.multiply(zahl(naechte)).divide(zahl(alle), 2, RoundingMode.HALF_UP);
    }

    private void pruefeEingaben(Statistikart art, LocalDate von, LocalDate bis) {
        if (art == null) {
            throw new IllegalArgumentException("Bitte eine Art der Auswertung wählen.");
        }
        if (von == null || bis == null) {
            throw new IllegalArgumentException("Bitte einen Zeitraum auswählen.");
        }
        if (bis.isBefore(von)) {
            throw new IllegalArgumentException("Das Ende des Zeitraums darf nicht vor dem Anfang liegen.");
        }
        if (bis.isAfter(von.plusYears(MAX_JAHRE))) {
            throw new IllegalArgumentException("Der Zeitraum darf höchstens " + MAX_JAHRE + " Jahre lang sein.");
        }
    }

    // Nächte von "von" bis "bis", beide zählen mit.
    private static long naechte(LocalDate von, LocalDate bis) {
        return ChronoUnit.DAYS.between(von, bis) + 1;
    }

    private static BigDecimal zahl(long wert) {
        return BigDecimal.valueOf(wert);
    }

    // Das frühere der beiden Daten. a darf null sein (noch kein Datum gefunden).
    private static LocalDate frueher(LocalDate a, LocalDate b) {
        return a == null || b.isBefore(a) ? b : a;
    }

    // Das spätere der beiden Daten. a darf null sein.
    private static LocalDate spaeter(LocalDate a, LocalDate b) {
        return a == null || b.isAfter(a) ? b : a;
    }
}
