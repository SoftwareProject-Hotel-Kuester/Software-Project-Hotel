// Leonard
package com.hsbi.hotelverwaltung.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

// Anschrift eines Benutzers (Gast oder Mitarbeiter).
// Liegt in einer eigenen Tabelle "adresse", so wie im Relationenmodell.
@Entity
public class Adresse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer adressId;

    private String strasse;
    private String hausnummer;
    private String plz;
    private String ort;
    private String land;

    // Leerer Konstruktor, den Hibernate zum Laden aus der Datenbank braucht.
    protected Adresse() {
    }

    public Adresse(String strasse, String hausnummer, String plz, String ort, String land) {
        this.strasse = strasse;
        this.hausnummer = hausnummer;
        this.plz = plz;
        this.ort = ort;
        this.land = land;
    }

    // Adresse in einer Zeile, z. B. "Hauptstraße 1, 33602 Bielefeld".
    public String alsText() {
        return strasse + " " + hausnummer + ", " + plz + " " + ort;
    }

    public Integer getAdressId() {
        return adressId;
    }

    public String getStrasse() {
        return strasse;
    }

    public void setStrasse(String strasse) {
        this.strasse = strasse;
    }

    public String getHausnummer() {
        return hausnummer;
    }

    public void setHausnummer(String hausnummer) {
        this.hausnummer = hausnummer;
    }

    public String getPlz() {
        return plz;
    }

    public void setPlz(String plz) {
        this.plz = plz;
    }

    public String getOrt() {
        return ort;
    }

    public void setOrt(String ort) {
        this.ort = ort;
    }

    public String getLand() {
        return land;
    }

    public void setLand(String land) {
        this.land = land;
    }
}
