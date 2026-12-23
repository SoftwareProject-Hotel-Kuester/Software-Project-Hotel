// Leonard
package com.hsbi.hotelverwaltung.domain;

// Ausstattung eines Zimmers: Economy, Standard oder Premium. Davon hängt der Preis ab.
public enum Zimmerklasse {

    ECONOMY("Economy"),
    STANDARD("Standard"),
    PREMIUM("Premium");

    private final String bezeichnung;

    Zimmerklasse(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Gibt den Namen zurück, der auf der Oberfläche angezeigt wird.
    public String getBezeichnung() {
        return bezeichnung;
    }
}