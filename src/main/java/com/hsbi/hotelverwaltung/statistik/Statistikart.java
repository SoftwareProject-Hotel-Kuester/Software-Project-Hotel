// Lukas
package com.hsbi.hotelverwaltung.statistik;

// Autor: DogaHSBI (Lukas Pohlmann)
// Die vier Arten der Auswertung (UC31, Schritt 2).
public enum Statistikart {

    GAESTE("Gästezahlen"),
    AUSLASTUNG("Auslastung"),
    UMSATZ("Umsatz"),
    KOSTEN("Kosten");

    private final String bezeichnung;

    Statistikart(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    // Lesbarer Name für die Oberfläche und die Dateien.
    public String getBezeichnung() {
        return bezeichnung;
    }
}
