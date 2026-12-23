// Leonard
package com.hsbi.hotelverwaltung.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

// Ein Hotelzimmer.
//
// Ein Zimmer hat zwei Status, die nichts miteinander zu tun haben:
// - zimmerstatus: belegt, nicht belegt oder gesperrt
// - reinigungsstatus: gereinigt, zu reinigen oder nicht reinigen
//
// Die Status kann man nicht einfach mit einem Setter ändern, sondern nur über
// Methoden wie einchecken() oder sperren(). So kann z. B. kein Zimmer "belegt"
// sein, obwohl niemand eingecheckt ist.
//
// @Entity: Spring/Hibernate legt für diese Klasse eine Tabelle "zimmer" an.
// Jedes Zimmer-Objekt entspricht einer Zeile in dieser Tabelle.
@Entity
public class Zimmer {

    // @Id: Diese Spalte ist der Primärschlüssel. Die Zimmernummer vergibt die
    // Hotelleitung selbst (UC01), deshalb wird sie nicht automatisch erzeugt.
    @Id
    private int zimmerNr;

    private int etage;

    // @Enumerated(EnumType.STRING): Der Enum-Wert wird als Text gespeichert
    // (z. B. "DOPPEL") statt als Zahl. So bleibt die Datenbank lesbar und
    // nichts geht kaputt, wenn sich die Reihenfolge der Enum-Werte ändert.
    @Enumerated(EnumType.STRING)
    private Belegungsart belegungsart;

    @Enumerated(EnumType.STRING)
    private Zimmerklasse zimmerklasse;

    @Enumerated(EnumType.STRING)
    private Zimmerstatus zimmerstatus;

    @Enumerated(EnumType.STRING)
    private Reinigungsstatus reinigungsstatus;

    // Warum das Zimmer gesperrt ist, z. B. "Fernseher ist defekt" (UC26).
    // Ist nur gefüllt, solange das Zimmer gesperrt ist.
    private String sperrgrund;

    // Leerer Konstruktor, den Hibernate zum Laden aus der Datenbank braucht.
    protected Zimmer() {
    }

    // Legt ein neues Zimmer an (UC01). Ein neues Zimmer ist frei und muss
    // vor dem ersten Gast noch gereinigt werden (UC01, Schritt 5).
    public Zimmer(int zimmerNr, int etage, Belegungsart belegungsart, Zimmerklasse zimmerklasse) {
        this.zimmerNr = zimmerNr;
        this.etage = etage;
        this.belegungsart = belegungsart;
        this.zimmerklasse = zimmerklasse;
        this.zimmerstatus = Zimmerstatus.NICHT_BELEGT;
        this.reinigungsstatus = Reinigungsstatus.ZU_REINIGEN;
    }

    // Ändert den Reinigungsstatus, z. B. bei der täglichen Reinigung (UC25).
    // Bekommt: den neuen Status, der darf nicht leer sein.
    public void reinigungsstatusAendern(Reinigungsstatus neu) {
        if (neu == null) {
            throw new IllegalArgumentException("Der Reinigungsstatus darf nicht leer sein.");
        }
        this.reinigungsstatus = neu;
    }

    // Sperrt das Zimmer wegen eines Defekts (UC26). Ist es schon gesperrt,
    // wird nur der Grund geändert (UC26 E1).
    // Auch ein belegtes Zimmer darf gesperrt werden, der Gast zieht dann um (UC09 E2).
    // Bekommt: den Sperrgrund, der ist Pflicht.
    public void sperren(String sperrgrund) {
        if (sperrgrund == null || sperrgrund.isBlank()) {
            throw new IllegalArgumentException("Der Sperrgrund ist ein Pflichtfeld.");
        }
        this.zimmerstatus = Zimmerstatus.GESPERRT;
        this.sperrgrund = sperrgrund.trim();
    }

    // Hebt die Sperre auf (UC27). Danach kann das Zimmer wieder gebucht werden,
    // muss vorher aber gereinigt werden (UC27, Schritt 6).
    // Gibt einen Fehler, wenn das Zimmer gar nicht gesperrt ist.
    public void sperreAufheben() {
        if (zimmerstatus != Zimmerstatus.GESPERRT) {
            throw new IllegalStateException("Zimmer " + zimmerNr + " ist nicht gesperrt.");
        }
        this.zimmerstatus = Zimmerstatus.NICHT_BELEGT;
        this.reinigungsstatus = Reinigungsstatus.ZU_REINIGEN;
        this.sperrgrund = null;
    }

    // Stellt das Zimmer beim Check-in auf "belegt" (UC22). Nur hier wird "belegt" gesetzt,
    // damit es immer zu einer eingecheckten Buchung passt.
    // Geht nicht, wenn das Zimmer gesperrt, schon belegt oder noch nicht gereinigt ist (UC22 E1).
    public void einchecken() {
        if (zimmerstatus == Zimmerstatus.GESPERRT) {
            throw new IllegalStateException("Zimmer " + zimmerNr + " ist gesperrt: " + sperrgrund);
        }
        if (zimmerstatus == Zimmerstatus.BELEGT) {
            throw new IllegalStateException("Zimmer " + zimmerNr + " ist bereits belegt.");
        }
        if (reinigungsstatus != Reinigungsstatus.GEREINIGT) {
            throw new IllegalStateException("Zimmer " + zimmerNr + " ist noch nicht gereinigt.");
        }
        this.zimmerstatus = Zimmerstatus.BELEGT;
    }

    // Gibt das Zimmer beim Check-out wieder frei (UC23). Danach muss es
    // gereinigt werden (UC23, Schritt 5).
    // Gibt einen Fehler, wenn das Zimmer gar nicht belegt ist.
    public void auschecken() {
        if (zimmerstatus != Zimmerstatus.BELEGT) {
            throw new IllegalStateException("Zimmer " + zimmerNr + " ist nicht belegt.");
        }
        this.zimmerstatus = Zimmerstatus.NICHT_BELEGT;
        this.reinigungsstatus = Reinigungsstatus.ZU_REINIGEN;
    }

    // true, wenn gerade ein Gast im Zimmer eingecheckt ist.
    public boolean istBelegt() {
        return zimmerstatus == Zimmerstatus.BELEGT;
    }

    // true, wenn das Zimmer gesperrt ist und deshalb nicht gebucht werden darf (UC26).
    public boolean istGesperrt() {
        return zimmerstatus == Zimmerstatus.GESPERRT;
    }

    // Kurzer Text für Listen, z. B. "304 (Standard, Doppelzimmer)".
    public String getKurzbeschreibung() {
        return zimmerNr + " (" + zimmerklasse.getBezeichnung() + ", " + belegungsart.getBezeichnung() + ")";
    }

    public int getZimmerNr() {
        return zimmerNr;
    }

    public int getEtage() {
        return etage;
    }

    public void setEtage(int etage) {
        this.etage = etage;
    }

    public Belegungsart getBelegungsart() {
        return belegungsart;
    }

    public void setBelegungsart(Belegungsart belegungsart) {
        this.belegungsart = belegungsart;
    }

    public Zimmerklasse getZimmerklasse() {
        return zimmerklasse;
    }

    public void setZimmerklasse(Zimmerklasse zimmerklasse) {
        this.zimmerklasse = zimmerklasse;
    }

    public Zimmerstatus getZimmerstatus() {
        return zimmerstatus;
    }

    public Reinigungsstatus getReinigungsstatus() {
        return reinigungsstatus;
    }

    public String getSperrgrund() {
        return sperrgrund;
    }
}
