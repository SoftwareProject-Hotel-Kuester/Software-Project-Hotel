// Simon
package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

import java.math.BigDecimal;

// Was ein Zimmer einer Klasse pro Nacht kostet, einmal belegt und einmal leer.
// Beispiel: "Standard: belegt 45,00 €, unbelegt 20,00 € pro Nacht".
// Gehört zu UC33 ErfasseKosten. Die Kostensätze sind dort die Vorbedingung.
//
// Warum zwei Sätze? Ein belegtes Zimmer kostet mehr (Reinigung, Wäsche, Strom).
// Ein leeres Zimmer kostet trotzdem etwas (Heizung, Instandhaltung).
//
// @Entity: Für diese Klasse gibt es eine Tabelle "kostensatz" in der Datenbank.
@Entity
public class Kostensatz {

    // @Id: Die Zimmerklasse ist der Schlüssel (wie im Relationenmodell).
    // Pro Klasse gibt es also genau einen Kostensatz.
    // @Enumerated(EnumType.STRING): Gespeichert wird der Text, z. B. "STANDARD".
    @Id
    @Enumerated(EnumType.STRING)
    private Zimmerklasse zimmerklasse;

    // Kosten für eine Nacht, in der das Zimmer belegt ist.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal kostenProNachtBelegt;

    // Kosten für eine Nacht, in der das Zimmer leer steht.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal kostenProNachtUnbelegt;

    // Leerer Konstruktor, den JPA zum Laden aus der Datenbank braucht.
    protected Kostensatz() {
    }

    // Legt einen Kostensatz für eine Zimmerklasse an.
    // Bekommt: die Zimmerklasse und die beiden Beträge pro Nacht.
    public Kostensatz(Zimmerklasse zimmerklasse, BigDecimal kostenProNachtBelegt,
                      BigDecimal kostenProNachtUnbelegt) {
        this.zimmerklasse = zimmerklasse;
        this.kostenProNachtBelegt = kostenProNachtBelegt;
        this.kostenProNachtUnbelegt = kostenProNachtUnbelegt;
    }

    // Getter: geben die gespeicherten Werte zurück. Keine Setter, weil UC33 die Sätze nur liest.

    public Zimmerklasse getZimmerklasse() {
        return zimmerklasse;
    }

    public BigDecimal getKostenProNachtBelegt() {
        return kostenProNachtBelegt;
    }

    public BigDecimal getKostenProNachtUnbelegt() {
        return kostenProNachtUnbelegt;
    }
}
