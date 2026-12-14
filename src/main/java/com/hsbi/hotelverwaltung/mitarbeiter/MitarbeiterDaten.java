// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Rolle;

import java.time.LocalDate;

// Eingaben aus der Maske "Mitarbeiter anlegen" (UC28).
// Die View füllt das Objekt, der MitarbeiterService prüft und speichert es.
public record MitarbeiterDaten(
        String vorname,
        String nachname,
        String email,
        String telefon,
        String strasse,
        String hausnummer,
        String plz,
        String ort,
        String land,
        LocalDate eintrittsdatum,
        Rolle rolle) {
}