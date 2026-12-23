// Leonard
package com.hsbi.hotelverwaltung.domain;

// Wie viele Personen in ein Zimmer passen: Einzel-, Doppel- oder Familienzimmer.
public enum Belegungsart {

    EINZEL("Einzelzimmer"),
    DOPPEL("Doppelzimmer"),
    FAMILIE("Familienzimmer");

    private final String bezeichnung;

    Belegungsart(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Gibt den Namen zurück, der auf der Oberfläche angezeigt wird.
    public String getBezeichnung() {
        return bezeichnung;
    }
}
