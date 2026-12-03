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

    // Prüft, ob ein Aufenthalt gerade läuft, damit die Liste ihn grün markieren kann.
    // Aktuell ist ein Aufenthalt, wenn
    //   - der Gast eingecheckt ist, oder
    //   - die Buchung "gebucht" ist und heute zwischen Anreise und Abreise liegt
    //     (Anreisetag zählt mit, Abreisetag nicht, weil der Gast dann auscheckt).
    // Stornierte und ausgecheckte Buchungen sind nie aktuell.
    // Bekommt: die Buchung und das heutige Datum. Gibt zurück: true oder false.
    public boolean istAktuell(Buchung buchung, LocalDate heute) {
        if (buchung.getStatus() == Buchungsstatus.EINGECHECKT) {
            return true;
        }
        boolean angereist = !buchung.getAnreise().isAfter(heute);
        boolean nochNichtAbgereist = buchung.getAbreise().isAfter(heute);
        return buchung.getStatus() == Buchungsstatus.GEBUCHT && angereist && nochNichtAbgereist;
    }
}
