package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Gast;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

// Fachregeln für die Aufenthaltshistorie. Gehört zu UC13 ZeigeAufenthaltshistorie.
// Ablauf: View → AufenthaltService → AufenthaltRepository → Datenbank.
// UC13 liest nur: Diese Klasse ändert keine Daten (Nachbedingung im Bericht).
//
// Als "Aufenthalt" zählt jede Buchung des Gastes, egal mit welchem Status
// (gebucht, eingecheckt, ausgecheckt, storniert). Der Status wird mit angezeigt.
//
// @Service: Spring erzeugt beim Start genau ein Objekt dieser Klasse.
@Service
public class AufenthaltService {

    // Über dieses Repository lesen wir die Buchungen eines Gastes.
    private final AufenthaltRepository aufenthaltRepository;

    // Den GastService nutzen wir, um den Gast zu laden (ladeGast aus UC12).
    private final GastService gastService;

    // Konstruktor: Spring übergibt Repository und Service automatisch.
    // Bekommt: das AufenthaltRepository und den GastService. Gibt nichts zurück.
    public AufenthaltService(AufenthaltRepository aufenthaltRepository, GastService gastService) {
        this.aufenthaltRepository = aufenthaltRepository;
        this.gastService = gastService;
    }

    // Lädt alle Aufenthalte eines Gastes, die neuesten zuerst (UC13, Schritt 4).
    // Bekommt: die Gastnummer.
    // Gibt zurück: Liste der Buchungen (leer = noch kein Aufenthalt, E1).
    // Wirft eine IllegalArgumentException, wenn es keinen Gast mit dieser Nummer gibt.
    public List<Buchung> ladeAufenthalte(int gastNr) {
        Gast gast = gastService.ladeGast(gastNr);
        return aufenthaltRepository.findByGastOrderByAnreiseDesc(gast);
    }

    // Status, die als echter Aufenthalt zählen: Der Gast war oder ist im Hotel.
    // Nur gebucht (noch nicht angereist) und storniert zählen nicht.
    private static final List<Buchungsstatus> ECHTE_AUFENTHALTE =
            List.of(Buchungsstatus.EINGECHECKT, Buchungsstatus.AUSGECHECKT);

    // Die letzten Aufenthalte aller Gäste, neueste Anreise zuerst (Liste auf der Startansicht der Seite,
    // damit sie nicht leer ist). Nur echte Aufenthalte bis heute, keine Buchungen in der Zukunft.
    // Bekommt: heute und wie viele höchstens. Gibt zurück: die Buchungen.
    public List<Buchung> letzteAufenthalte(LocalDate heute, int anzahl) {
        List<Buchung> alle = aufenthaltRepository
                .findTop20ByStatusInAndAnreiseLessThanEqualOrderByAnreiseDescBuchungsNrDesc(ECHTE_AUFENTHALTE, heute);
        return alle.subList(0, Math.min(anzahl, alle.size()));
    }

    // Kennzahl "Im Haus": Gäste, die gerade eingecheckt sind.
    public long anzahlImHaus() {
        return aufenthaltRepository.countByStatus(Buchungsstatus.EINGECHECKT);
    }

    // Kennzahl "Anreisen diesen Monat": echte Aufenthalte mit Anreise vom 1. des Monats bis heute.
    public long anzahlAnreisenDiesenMonat(LocalDate heute) {
        return aufenthaltRepository.countByStatusInAndAnreiseBetween(ECHTE_AUFENTHALTE, heute.withDayOfMonth(1), heute);
    }

    // Kennzahl "Aufenthalte gesamt": alle echten Aufenthalte, egal wann.
    public long anzahlAufenthalteGesamt() {
        return aufenthaltRepository.countByStatusIn(ECHTE_AUFENTHALTE);
    }

    // Prüft, ob ein Aufenthalt gerade läuft, damit die Liste ihn grün markieren kann.
    // Aktuell ist ein Aufenthalt nur, wenn der Gast eingecheckt ist (UC22) und noch nicht
    // ausgecheckt hat (UC23). Eine Buchung, deren Anreise heute ist, zählt erst nach dem
    // Check-in, denn bis dahin ist der Gast noch nicht im Hotel.
    // Bekommt: die Buchung. Gibt zurück: true oder false.
    public boolean istAktuell(Buchung buchung) {
        return buchung.getStatus() == Buchungsstatus.EINGECHECKT;
    }
}
