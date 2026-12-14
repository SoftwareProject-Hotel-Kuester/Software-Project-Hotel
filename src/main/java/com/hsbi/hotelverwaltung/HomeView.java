// Philipp Fast
package com.hsbi.hotelverwaltung;

import com.hsbi.hotelverwaltung.design.HotelseiteView;
import com.hsbi.hotelverwaltung.startseite.MitarbeiterStartView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

/**
 * Einstiegsadresse "/". Zeigt selbst nichts an, sondern leitet je nach Rolle
 * zur passenden Startseite weiter. Hierher schickt Spring Security nach dem Login.
 * Besucher ohne Login und Gäste landen auf der Hotel-Website (HotelseiteView).
 * Anmelden können sie sich dort oben rechts.
 *
 * AnonymousAllowed: Auch Besucher ohne Login dürfen die Adresse aufrufen.
 * BeforeEnterObserver: Vaadin ruft beforeEnter auf, bevor die Seite angezeigt wird.
 * forwardTo: Leitet zu einer anderen Seite weiter, ohne dass diese hier erscheint.
 * Serializable: Java kann solche Objekte in Bytes umwandeln, Vaadin speichert so die Seiten einer Sitzung.
 * transient: Das Feld wird dabei übersprungen, nötig bei Objekten, die sich nicht umwandeln lassen.
 */
@Route("")
@AnonymousAllowed
public class HomeView extends Div implements BeforeEnterObserver {

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in Kopfzeile).
    private final transient AuthenticationContext authContext;

    public HomeView(AuthenticationContext authContext) {
        this.authContext = authContext;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        // Mitarbeiter und Hotelleitung kommen in die Verwaltung.
        // Alle anderen (Besucher ohne Login und Gäste) sehen die Hotel-Website (Design "Schlosspark").
        if (authContext.hasAnyRole("MITARBEITER", "HOTELLEITUNG")) {
            event.forwardTo(MitarbeiterStartView.class);
        } else {
            event.forwardTo(HotelseiteView.class);
        }
    }
}