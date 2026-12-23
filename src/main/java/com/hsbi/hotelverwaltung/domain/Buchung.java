// Leonard
package com.hsbi.hotelverwaltung.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// Eine Buchung: Ein Gast bucht ein Zimmer für einen bestimmten Zeitraum.
// stornieren() kommt aus UC20 und wird auch für UC10 genutzt.
// einchecken() und auschecken() kommen aus UC22 und UC23.
@Entity
public class Buchung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer buchungsNr;

    @Column(nullable = false)
    private LocalDate anreise;

    @Column(nullable = false)
    private LocalDate abreise;

    // Der Preis wird beim Buchen festgelegt. Ändern sich später die Preise, bleibt er gleich (UC03).
    @Column(precision = 10, scale = 2)
    private BigDecimal gesamtpreis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Buchungsstatus status;

    private LocalDate erstelltAm;

    @ManyToOne(optional = false)
    @JoinColumn(name = "gast_id", nullable = false)
    private Gast gast;

    @ManyToOne(optional = false)
    @JoinColumn(name = "zimmer_nr", nullable = false)
    private Zimmer zimmer;

    // Leerer Konstruktor, den Hibernate zum Laden aus der Datenbank braucht.
    protected Buchung() {
    }

    public Buchung(Gast gast, Zimmer zimmer, LocalDate anreise, LocalDate abreise, BigDecimal gesamtpreis) {
        if (!abreise.isAfter(anreise)) {
            throw new IllegalArgumentException("Die Abreise muss nach der Anreise liegen.");
        }
        this.gast = gast;
        this.zimmer = zimmer;
        this.anreise = anreise;
        this.abreise = abreise;
        this.gesamtpreis = gesamtpreis;
        this.status = Buchungsstatus.GEBUCHT;
        this.erstelltAm = LocalDate.now();
    }

    // Anzahl der Nächte, z. B. 15.06. bis 18.06. = 3 Nächte.
    public long anzahlNaechte() {
        return ChronoUnit.DAYS.between(anreise, abreise);
    }

    // true, wenn die Buchung noch kommt oder gerade läuft (Abreise ist heute oder später).
    public boolean istAnstehend(LocalDate heute) {
        return !abreise.isBefore(heute);
    }

    // Darf der Gast die Buchung selbst ändern oder stornieren (UC19, UC20)?
    // Nur wenn sie noch "gebucht" ist und die Anreise noch nicht erreicht ist.
    public boolean kannVomGastGeaendertWerden(LocalDate heute) {
        return status == Buchungsstatus.GEBUCHT && anreise.isAfter(heute);
    }

    // Storniert die Buchung (UC20, Mitarbeiter nutzen sie in UC10).
    // Geht nur, wenn die Buchung noch "gebucht" ist.
    // Das Zimmer ist danach automatisch wieder frei, weil die
    // Verfügbarkeitsprüfung stornierte Buchungen nicht mitzählt.
    public void stornieren() {
        if (status != Buchungsstatus.GEBUCHT) {
            throw new IllegalStateException("Nur gebuchte Buchungen können storniert werden.");
        }
        status = Buchungsstatus.STORNIERT;
    }

    // Checkt den Gast ein (UC22). Geht nur, wenn die Buchung "gebucht" ist.
    // Das Zimmer stellt zimmer.einchecken() auf "belegt". Beides zusammen macht der
    // CheckinService, damit Buchung und Zimmer immer zusammenpassen.
    public void einchecken() {
        if (status != Buchungsstatus.GEBUCHT) {
            throw new IllegalStateException("Nur gebuchte Buchungen können eingecheckt werden.");
        }
        status = Buchungsstatus.EINGECHECKT;
    }

    // Checkt den Gast aus (UC23). Geht nur, wenn die Buchung "eingecheckt" ist.
    // Das Zimmer stellt zimmer.auschecken() auf "nicht belegt" und "zu reinigen".
    // Beides zusammen macht der CheckoutService.
    public void auschecken() {
        if (status != Buchungsstatus.EINGECHECKT) {
            throw new IllegalStateException("Nur eingecheckte Buchungen können ausgecheckt werden.");
        }
        status = Buchungsstatus.AUSGECHECKT;
    }

    public Integer getBuchungsNr() {
        return buchungsNr;
    }

    public LocalDate getAnreise() {
        return anreise;
    }

    public void setAnreise(LocalDate anreise) {
        this.anreise = anreise;
    }

    public LocalDate getAbreise() {
        return abreise;
    }

    public void setAbreise(LocalDate abreise) {
        this.abreise = abreise;
    }

    public BigDecimal getGesamtpreis() {
        return gesamtpreis;
    }

    public void setGesamtpreis(BigDecimal gesamtpreis) {
        this.gesamtpreis = gesamtpreis;
    }

    public Buchungsstatus getStatus() {
        return status;
    }

    public void setStatus(Buchungsstatus status) {
        this.status = status;
    }

    public LocalDate getErstelltAm() {
        return erstelltAm;
    }

    public Gast getGast() {
        return gast;
    }

    public Zimmer getZimmer() {
        return zimmer;
    }

    public void setZimmer(Zimmer zimmer) {
        this.zimmer = zimmer;
    }
}
