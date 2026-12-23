// Leonard
package com.hsbi.hotelverwaltung.domain;

// Ob ein Zimmer gerade belegt, frei oder gesperrt ist.
public enum Zimmerstatus {

    BELEGT("belegt"),
    NICHT_BELEGT("nicht belegt"),
    GESPERRT("gesperrt");

    private final String bezeichnung;

    Zimmerstatus(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Gibt den Namen zurück, der auf der Oberfläche angezeigt wird.
    public String getBezeichnung() {
        return bezeichnung;
    }
}
