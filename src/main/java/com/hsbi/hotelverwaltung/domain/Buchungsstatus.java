// Leonard
package com.hsbi.hotelverwaltung.domain;

// Status einer Buchung.
// Normaler Ablauf: gebucht -> eingecheckt -> ausgecheckt. Oder: gebucht -> storniert.
public enum Buchungsstatus {

    GEBUCHT("gebucht"),
    EINGECHECKT("eingecheckt"),
    AUSGECHECKT("ausgecheckt"),
    STORNIERT("storniert");

    private final String bezeichnung;

    Buchungsstatus(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Gibt den Namen zurück, der auf der Oberfläche angezeigt wird.
    public String getBezeichnung() {
        return bezeichnung;
    }
}
