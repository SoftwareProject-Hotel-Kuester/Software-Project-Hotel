// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.hsbi.hotelverwaltung.domain.Rolle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// Datenbankzugriff nur auf Mitarbeiter, Gäste sind hier nicht dabei.
public interface MitarbeiterRepository extends JpaRepository<Mitarbeiter, Integer> {

    // Für die Mitarbeiterliste, nach Nachname und dann Vorname sortiert.
    List<Mitarbeiter> findAllByOrderByNachnameAscVornameAsc();

    // Alle mit einer Rolle. Damit prüfen wir, ob noch eine zweite Hotelleitung da ist.
    List<Mitarbeiter> findByRolle(Rolle rolle);
}