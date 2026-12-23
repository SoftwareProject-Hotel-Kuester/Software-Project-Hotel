// Simon
package com.hsbi.hotelverwaltung.kosten;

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

// Die Kosten einer Zimmerklasse für einen Zeitraum.
// Beispiel: "Standard, 01.11.2026 bis 30.11.2026: 9.350,00 €".
// Gehört zu UC33 ErfasseKosten. Die Statistik (UC31) zieht die Kosten später vom Umsatz ab.
@Entity
public class Kostenposten {

    // Laufende Nummer, die Datenbank vergibt sie selbst (1, 2, 3, ...).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer kostenNr;

    // Erste Nacht des Zeitraums.
    @Column(nullable = false)
    private LocalDate zeitraumVon;

    // Letzte Nacht des Zeitraums (zählt mit).
    @Column(nullable = false)
    private LocalDate zeitraumBis;

    // Für welche Zimmerklasse die Kosten gelten.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Zimmerklasse zimmerklasse;

    // Die berechneten Kosten. Wird erst durch berechnen(...) gesetzt.
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal betrag;

    // Leerer Konstruktor, den JPA zum Laden aus der Datenbank braucht.
    protected Kostenposten() {
    }

    // Legt einen Kostenposten für eine Klasse und einen Zeitraum an. Der Betrag fehlt noch.
    // Bekommt: erste Nacht, letzte Nacht und die Zimmerklasse.
    public Kostenposten(LocalDate zeitraumVon, LocalDate zeitraumBis, Zimmerklasse zimmerklasse) {
        this.zeitraumVon = zeitraumVon;
        this.zeitraumBis = zeitraumBis;
        this.zimmerklasse = zimmerklasse;
    }

    // Berechnet den Betrag und merkt ihn sich (UC33, Schritt 3).
    // Formel: belegte Nächte × Satz belegt + unbelegte Nächte × Satz unbelegt.
    // Bekommt: die Anzahl belegter und unbelegter Nächte und den Kostensatz der Klasse.
    // Gibt zurück: den berechneten Betrag.
    public BigDecimal berechnen(int belegteNaechte, int unbelegteNaechte, Kostensatz satz) {
        // BigDecimal.valueOf macht aus der Anzahl eine Zahl, mit der man Geld multiplizieren kann.
        BigDecimal kostenBelegt = satz.getKostenProNachtBelegt().multiply(BigDecimal.valueOf(belegteNaechte));
        BigDecimal kostenUnbelegt = satz.getKostenProNachtUnbelegt().multiply(BigDecimal.valueOf(unbelegteNaechte));

        this.betrag = kostenBelegt.add(kostenUnbelegt);
        return betrag;
    }

    // Getter: geben die gespeicherten Werte zurück. Keine Setter, der Betrag kommt nur aus berechnen(...).

    public Integer getKostenNr() {
        return kostenNr;
    }

    public LocalDate getZeitraumVon() {
        return zeitraumVon;
    }

    public LocalDate getZeitraumBis() {
        return zeitraumBis;
    }

    public Zimmerklasse getZimmerklasse() {
        return zimmerklasse;
    }

    public BigDecimal getBetrag() {
        return betrag;
    }
}
