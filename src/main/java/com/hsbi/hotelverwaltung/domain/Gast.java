// Leonard
package com.hsbi.hotelverwaltung.domain;

import jakarta.persistence.Entity;

import java.time.LocalDate;
import java.util.Objects;

// Ein Gast des Hotels. Name, E-Mail, Telefon und Adresse erbt er von Benutzer.
//
// Als Gastnummer nehmen wir einfach die Benutzer-ID.
// Eine zweite, eigene Nummer würde nur eine extra Zählung in der Datenbank brauchen.
@Entity
public class Gast extends Benutzer {

    private LocalDate geburtsdatum;

    // false, wenn ein Mitarbeiter den Gast angelegt hat und der Gast kein Login hat (UC11).
    private boolean hatKonto;

    // Wünsche des Gastes als Freitext, z. B. "ruhiges Zimmer, hohe Etage".
    private String praeferenzen;

    // Leerer Konstruktor, den Hibernate zum Laden aus der Datenbank braucht.
    protected Gast() {
    }

    public Gast(String email, String vorname, String nachname, LocalDate geburtsdatum) {
        super(email, vorname, nachname);
        this.geburtsdatum = geburtsdatum;
    }

    // Die Gastnummer ist die Benutzer-ID, z. B. für die Gastsuche der Mitarbeiter (UC12, UC13).
    public Integer getGastNr() {
        return getBenutzerId();
    }

    // Prüft, ob zwei Gast-Objekte derselbe Gast sind (gleiche Gastnummer).
    // Brauchen wir z. B. für die Frage: Gehört diese Buchung dem angemeldeten Gast?
    public boolean istDerselbeWie(Gast anderer) {
        return anderer != null && getGastNr() != null && Objects.equals(getGastNr(), anderer.getGastNr());
    }

    public LocalDate getGeburtsdatum() {
        return geburtsdatum;
    }

    public void setGeburtsdatum(LocalDate geburtsdatum) {
        this.geburtsdatum = geburtsdatum;
    }

    public boolean isHatKonto() {
        return hatKonto;
    }

    public void setHatKonto(boolean hatKonto) {
        this.hatKonto = hatKonto;
    }

    public String getPraeferenzen() {
        return praeferenzen;
    }

    public void setPraeferenzen(String praeferenzen) {
        this.praeferenzen = praeferenzen;
    }
}
