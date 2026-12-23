// Leonard und Simon
package com.hsbi.hotelverwaltung.domain;

import org.springframework.data.jpa.repository.JpaRepository;

// Zugriff auf die Tabelle "zimmer". Der Schlüssel ist die Zimmernummer.
public interface ZimmerRepository extends JpaRepository<Zimmer, Integer> {

    // Zählt die Zimmer einer Klasse direkt in der Datenbank (für UC33 ErfasseKosten).
    // Spring Data baut die Abfrage aus dem Namen: countBy... = zählen, Zimmerklasse = Bedingung.
    // Gesperrte Zimmer zählen mit, weil sie trotzdem Kosten verursachen (z. B. Heizung).
    long countByZimmerklasse(Zimmerklasse zimmerklasse);
}
