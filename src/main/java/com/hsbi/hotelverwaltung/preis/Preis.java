package com.hsbi.hotelverwaltung.preis;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;
import java.time.LocalDate;

// Nachtpreis für alle Zimmer einer Klasse und Belegungsart ab einem Datum,
// z. B. "Standard, Doppelzimmer, 120,00 € ab 01.01.2027". Gehört zu UC03, gelesen von UC05.
// @Entity: Hibernate legt dafür die Tabelle "preis" an, ein Objekt ist eine Zeile.
@Entity
public class Preis {

    // @Id: eindeutiger Schlüssel. @GeneratedValue: Die Datenbank vergibt die Nummer selbst.
    // Doppelte Preise verhindert der PreisService (UC03, Schritt 4).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer preisNr;

    // @Enumerated(EnumType.STRING): gespeichert als Text (z. B. "STANDARD"), damit die Datenbank lesbar bleibt.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Zimmerklasse zimmerklasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Belegungsart belegungsart;

    // Geld immer als BigDecimal, weil double beim Rechnen Rundungsfehler macht. 2 Stellen hinter dem Komma.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal nachtpreis;

    @Column(nullable = false)
    private LocalDate gueltigAb;

    // Letzter gültiger Tag. null heißt: gilt, bis ein neuer Preis ihn beendet (UC03, E1).
    private LocalDate gueltigBis;

    // Leerer Konstruktor nur für JPA (zum Laden aus der Datenbank).
    protected Preis() {
    }

    // Neuer Preis ab gueltigAb, zunächst ohne Ende (UC03, Schritt 3).
    public Preis(Zimmerklasse zimmerklasse, Belegungsart belegungsart, BigDecimal nachtpreis, LocalDate gueltigAb) {
        this.zimmerklasse = zimmerklasse;
        this.belegungsart = belegungsart;
        this.nachtpreis = nachtpreis;
        this.gueltigAb = gueltigAb;
    }

    // Gibt true zurück, wenn der Preis an diesem Tag gilt (von gueltigAb bis einschließlich gueltigBis).
    public boolean giltAm(LocalDate datum) {
        if (datum.isBefore(gueltigAb)) {
            return false;
        }
        // Ohne Enddatum gilt der Preis unbegrenzt.
        if (gueltigBis == null) {
            return true;
        }
        return !datum.isAfter(gueltigBis);
    }

    // Beendet den Preis am letzten Tag, wenn ein neuer Preis beginnt (UC03, E1 Schritt 7).
    // Wirft eine IllegalArgumentException, wenn der letzte Tag vor gueltigAb liegt,
    // denn ein Preis, der vor seinem Anfang endet, würde nie gelten.
    public void beenden(LocalDate letzterTag) {
        if (letzterTag.isBefore(gueltigAb)) {
            throw new IllegalArgumentException("Der Preis kann nicht vor seinem Gültigkeitsbeginn ("
                    + gueltigAb + ") enden.");
        }
        this.gueltigBis = letzterTag;
    }

    // Getter. Bewusst ohne Setter: Ändern nur über Fachmethoden wie beenden().

    public Integer getPreisNr() {
        return preisNr;
    }

    public Zimmerklasse getZimmerklasse() {
        return zimmerklasse;
    }

    public Belegungsart getBelegungsart() {
        return belegungsart;
    }

    public BigDecimal getNachtpreis() {
        return nachtpreis;
    }

    public LocalDate getGueltigAb() {
        return gueltigAb;
    }

    public LocalDate getGueltigBis() {
        return gueltigBis;
    }
}
