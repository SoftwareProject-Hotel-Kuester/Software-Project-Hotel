// Leonard
package com.hsbi.hotelverwaltung.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Zugriff auf die Tabelle "gast". Die Methoden baut Spring selbst.
public interface GastRepository extends JpaRepository<Gast, Integer> {

    // Sucht einen Gast über seine E-Mail (das ist auch sein Anmeldename).
    Optional<Gast> findByEmail(String email);
}
