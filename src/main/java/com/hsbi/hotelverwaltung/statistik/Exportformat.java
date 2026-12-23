// Lukas
package com.hsbi.hotelverwaltung.statistik;

// Autor: DogaHSBI (Lukas Pohlmann)
// Die Dateiformate des Exports (UC32, Schritt 2).
public enum Exportformat {

    PDF("PDF mit Diagramm", "pdf", "application/pdf"),
    CSV("CSV (Rohdaten)", "csv", "text/csv;charset=utf-8"),
    EXCEL("Excel (Rohdaten)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final String bezeichnung;
    private final String endung;
    private final String inhaltstyp;

    Exportformat(String bezeichnung, String endung, String inhaltstyp) {
        this.bezeichnung = bezeichnung;
        this.endung = endung;
        this.inhaltstyp = inhaltstyp;
    }

    public String getBezeichnung() {
        return bezeichnung;
    }

    public String getEndung() {
        return endung;
    }

    // Sagt dem Browser, was für eine Datei er bekommt.
    public String getInhaltstyp() {
        return inhaltstyp;
    }
}
