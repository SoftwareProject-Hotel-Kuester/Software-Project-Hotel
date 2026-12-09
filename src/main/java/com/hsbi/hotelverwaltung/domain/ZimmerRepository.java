package com.hsbi.hotelverwaltung.domain;

import org.springframework.data.jpa.repository.JpaRepository;

// Zugriff auf die Tabelle "zimmer". Der Schlüssel ist die Zimmernummer.
public interface ZimmerRepository extends JpaRepository<Zimmer, Integer> {
}
