// Leonard
package com.hsbi.hotelverwaltung.domain;

// Ob ein Zimmer sauber ist.
// Brauchen wir bei der täglichen Reinigung (UC25) und beim Check-in (UC22).
public enum Reinigungsstatus {

    GEREINIGT("gereinigt"),
    ZU_REINIGEN("zu reinigen"),
    NICHT_REINIGEN("nicht reinigen");

    private final String bezeichnung;

    Reinigungsstatus(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Gibt den Namen zurück, der auf der Oberfläche angezeigt wird.
    public String getBezeichnung() {
        return bezeichnung;
    }
}
