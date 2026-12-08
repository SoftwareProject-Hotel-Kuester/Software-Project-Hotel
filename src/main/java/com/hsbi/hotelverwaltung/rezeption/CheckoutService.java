package com.hsbi.hotelverwaltung.rezeption;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.ZimmerRepository;
import com.hsbi.hotelverwaltung.preis.PreisService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Fachregeln für den Check-out. Gehört zu UC23 FühreCheckOutDurch.
// Ablauf: View → CheckoutService → Repositories → Datenbank.
//
// Was beim Check-out passiert:
//   Buchung "eingecheckt" → "ausgecheckt"              (Buchung.auschecken(), neu in UC23)
//   Zimmer  "belegt" → "nicht belegt" + "zu reinigen"  (Zimmer.auschecken(), von Giuli / Zimmerstatus)
// Beides geschieht zusammen in einer Transaktion: entweder beides oder nichts.
//
// E1 (Gast reist früher ab): Abreise wird auf heute gesetzt und der Preis mit
// Simons PreisService (UC05) neu berechnet, so wie Fynn es beim Ändern einer Buchung macht (UC09).
// Eine Rechnung gibt es nicht (RB6: keine Zahlungsabwicklung).
//
// "heute" wird als Parameter übergeben statt LocalDate.now() zu benutzen.
// So können die Tests jeden beliebigen Tag durchspielen.
@Service
public class CheckoutService {

    private final CheckoutRepository checkoutRepository;
    private final ZimmerRepository zimmerRepository;

    // Neuer Preis bei vorzeitiger Abreise (UC05 BerechnePreis von Simon).
    private final PreisService preisService;

    // Konstruktor: Spring übergibt alles automatisch.
    public CheckoutService(CheckoutRepository checkoutRepository, ZimmerRepository zimmerRepository,
                           PreisService preisService) {
        this.checkoutRepository = checkoutRepository;
        this.zimmerRepository = zimmerRepository;
        this.preisService = preisService;
    }

    // Liste der Gäste, die ausgecheckt werden können (UC23, Schritt 2).
    // Das sind alle eingecheckten Buchungen: überfällige, heute abreisende und (für E1)
    // Gäste, die eigentlich erst später abreisen.
    // Gibt zurück: die Buchungen, früheste Abreise zuerst (leer, wenn niemand eingecheckt ist).
    public List<Buchung> ladeEingecheckte() {
        return checkoutRepository.findByStatusOrderByAbreiseAsc(Buchungsstatus.EINGECHECKT);
    }

    // Lädt eine Buchung mit ihrem aktuellen Stand, z. B. für die Aufenthaltsübersicht (Schritt 4).
    // Bekommt: die Buchungsnummer. Gibt zurück: die Buchung.
    // Wirft eine IllegalArgumentException, wenn es die Buchung nicht gibt.
    public Buchung ladeBuchung(int buchungsNr) {
        Optional<Buchung> buchung = checkoutRepository.findById(buchungsNr);
        if (buchung.isEmpty()) {
            throw new IllegalArgumentException("Es gibt keine Buchung mit der Nummer " + buchungsNr + ".");
        }
        return buchung.get();
    }

    // Reist der Gast früher ab als gebucht (UC23 E1, Schritt 4)?
    // Bekommt: die Buchung und heute. Gibt zurück: true, wenn die gebuchte Abreise in der Zukunft liegt.
    public boolean reistFrueherAb(Buchung buchung, LocalDate heute) {
        return buchung.getAbreise().isAfter(heute);
    }

    // Hätte der Gast schon abreisen müssen?
    // Bekommt: die Buchung und heute. Gibt zurück: true, wenn die gebuchte Abreise vorbei ist.
    public boolean istUeberfaellig(Buchung buchung, LocalDate heute) {
        return buchung.getAbreise().isBefore(heute);
    }

    // Neuer Gesamtpreis, wenn der Aufenthalt auf heute verkürzt wird (UC23 E1, Schritt 6).
    // Berechnet wird jede Nacht von der Anreise bis heute (PreisService, UC05).
    // Sonderfall: Reist der Gast am Anreisetag wieder ab, wäre das 0 Nächte.
    // Dann wird eine Nacht berechnet, weil das Zimmer für diese Nacht belegt war.
    // Bekommt: die Buchung und heute. Gibt zurück: den neuen Gesamtpreis. Ändert nichts.
    // Wirft eine IllegalArgumentException, wenn für eine Nacht kein Preis hinterlegt ist (UC05, E2).
    public BigDecimal berechneVerkuerztenPreis(Buchung buchung, LocalDate heute) {
        LocalDate bisNacht = heute;
        if (!heute.isAfter(buchung.getAnreise())) {
            bisNacht = buchung.getAnreise().plusDays(1);
        }
        return preisService.berechnePreis(buchung.getZimmer(), buchung.getAnreise(), bisNacht);
    }

    // Checkt den Gast aus (UC23, Schritt 5 und 6 bzw. E1 Schritt 6).
    // Bekommt:
    //   buchungsNr  – die Buchung
    //   verkuerzen  – true = E1: Aufenthalt auf heute verkürzen und Preis neu berechnen
    //   heute       – das heutige Datum
    // Gibt zurück: die ausgecheckte Buchung.
    // Wirft eine IllegalStateException oder IllegalArgumentException mit Meldung, wenn
    //   - die Buchung nicht "eingecheckt" ist,
    //   - die gebuchte Abreise in der Zukunft liegt, aber nicht verkürzt werden soll,
    //   - verkürzt werden soll, obwohl die Abreise nicht in der Zukunft liegt,
    //   - für eine Nacht kein Preis hinterlegt ist (nur E1).
    // Bei einem Fehler wird nichts gespeichert.
    @Transactional
    public Buchung auschecken(int buchungsNr, boolean verkuerzen, LocalDate heute) {
        // Schritt 1: Buchung frisch laden und Vorbedingung prüfen.
        Buchung buchung = ladeBuchung(buchungsNr);
        if (buchung.getStatus() != Buchungsstatus.EINGECHECKT) {
            throw new IllegalStateException("Buchung " + buchungsNr + " hat den Status \""
                    + buchung.getStatus().getBezeichnung() + "\" und kann nicht ausgecheckt werden.");
        }

        // Schritt 2: Vorzeitige Abreise (E1) nur mit ausdrücklicher Verkürzung.
        if (verkuerzen) {
            if (!reistFrueherAb(buchung, heute)) {
                throw new IllegalStateException("Die Abreise von Buchung " + buchungsNr
                        + " liegt nicht in der Zukunft. Es gibt nichts zu verkürzen.");
            }
            // Erst den Preis berechnen (braucht noch die alte Buchung), dann die Abreise ändern.
            buchung.setGesamtpreis(berechneVerkuerztenPreis(buchung, heute));
            buchung.setAbreise(heute);
        } else if (reistFrueherAb(buchung, heute)) {
            throw new IllegalStateException("Buchung " + buchungsNr + " endet erst am " + buchung.getAbreise()
                    + ". Bitte den Aufenthalt auf heute verkürzen.");
        }

        // Schritt 3: Buchung auf "ausgecheckt" setzen.
        buchung.auschecken();

        // Schritt 4: Zimmer freigeben, aber nur, wenn kein anderer eingecheckter Gast mehr darin wohnt.
        Zimmer zimmer = buchung.getZimmer();
        boolean nochJemandImZimmer = checkoutRepository.existsByZimmerAndStatusAndBuchungsNrNot(
                zimmer, Buchungsstatus.EINGECHECKT, buchung.getBuchungsNr());
        if (!nochJemandImZimmer) {
            if (zimmer.istBelegt()) {
                // "nicht belegt" + "zu reinigen" (Zimmer.auschecken() von Giuli)
                zimmer.auschecken();
            } else {
                // Zimmer war nicht als belegt markiert (z. B. alte Testdaten): trotzdem reinigen lassen.
                zimmer.reinigungsstatusAendern(Reinigungsstatus.ZU_REINIGEN);
            }
            zimmerRepository.save(zimmer);
        }

        // Schritt 5: Buchung speichern.
        return checkoutRepository.save(buchung);
    }
}
