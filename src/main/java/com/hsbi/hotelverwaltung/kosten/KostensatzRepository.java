// Simon
package com.hsbi.hotelverwaltung.kosten;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.springframework.data.jpa.repository.JpaRepository;

// Datenbankzugriff auf Kostensätze. Gehört zu UC33 ErfasseKosten.
// Spring Data erzeugt save, findById, findAll usw. automatisch.
// Der Schlüssel ist die Zimmerklasse, deshalb steht hier Zimmerklasse statt Integer.
public interface KostensatzRepository extends JpaRepository<Kostensatz, Zimmerklasse> {
}
