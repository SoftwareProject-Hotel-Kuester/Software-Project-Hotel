package com.hsbi.hotelverwaltung.gast;

import com.hsbi.hotelverwaltung.domain.Gast;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Ein Eintrag im Änderungsprotokoll der Gästeprofile: welcher Gast, wann, von wem, angelegt oder bearbeitet.
// Gehört zu UC11 LegeGastprofilAn und UC12 BearbeiteGastprofil.
// Wird für die Liste "Zuletzt geändert" auf der Seite "Gästeprofil bearbeiten" gebraucht.
//
// Warum eine eigene Tabelle und kein Feld im Gast? So bleibt die gemeinsame Klasse domain.Gast
// unverändert, und man sieht zusätzlich, WER die Änderung gemacht hat.
//
// @Entity: Hibernate legt dafür die Tabelle "gastaenderung" an (ddl-auto: update).
@Entity
@Table(name = "gastaenderung")
public class Gastaenderung {

    // Was wurde gemacht?
    public enum Art {
        ANGELEGT("angelegt"),
        BEARBEITET("bearbeitet");

        private final String bezeichnung;

        Art(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String getBezeichnung() {
            return bezeichnung;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer aenderungsNr;

    // Fremdschlüssel auf den Gast (Spalte gast_id).
    @ManyToOne(optional = false)
    @JoinColumn(name = "gast_id")
    private Gast gast;

    @Column(nullable = false)
    private LocalDateTime zeitpunkt;

    // Als Text gespeichert ("ANGELEGT"), damit die Datenbank lesbar bleibt.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Art art;

    // Name der Person, die angemeldet war, z. B. "Max Mitarbeiter" oder "Anna Schmidt (Gast)".
    // "System", wenn niemand angemeldet war (Testdaten beim Start, Tests).
    private String geaendertVon;

    // Für Hibernate.
    protected Gastaenderung() {
    }

    public Gastaenderung(Gast gast, Art art, String geaendertVon, LocalDateTime zeitpunkt) {
        this.gast = gast;
        this.art = art;
        this.geaendertVon = geaendertVon;
        this.zeitpunkt = zeitpunkt;
    }

    public Integer getAenderungsNr() {
        return aenderungsNr;
    }

    public Gast getGast() {
        return gast;
    }

    public LocalDateTime getZeitpunkt() {
        return zeitpunkt;
    }

    public Art getArt() {
        return art;
    }

    public String getGeaendertVon() {
        return geaendertVon;
    }
}
