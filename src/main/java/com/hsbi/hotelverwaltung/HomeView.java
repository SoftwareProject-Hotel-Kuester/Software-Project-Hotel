package com.hsbi.hotelverwaltung;

import com.hsbi.hotelverwaltung.gaesteportal.GaesteStartView;
import com.hsbi.hotelverwaltung.startseite.MitarbeiterStartView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

/**
 * Einstiegsadresse "/". Zeigt selbst nichts an, sondern leitet je nach Rolle
 * zur passenden Startseite weiter. Hierher schickt Spring Security nach dem Login.
 * Besucher ohne Login landen wie auf einer normalen Hotelseite direkt in der
 * Zimmersuche (UC16). Anmelden können sie sich dort oben rechts.
 *
 * Begriffe:
 * AnonymousAllowed: Auch Besucher ohne Login dürfen die Adresse aufrufen.
 * BeforeEnterObserver: Vaadin ruft beforeEnter auf, bevor die Seite angezeigt wird.
 * forwardTo: Leitet zu einer anderen Seite weiter, ohne dass diese hier erscheint.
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
        // Niemand angemeldet: direkt zur Zimmersuche statt zum Login.
        if (!authContext.isAuthenticated()) {
            event.forwardTo(ZimmersucheView.class);
        } else if (authContext.hasAnyRole("MITARBEITER", "HOTELLEITUNG")) {
            event.forwardTo(MitarbeiterStartView.class);
        } else {
            event.forwardTo(GaesteStartView.class);
        }
    }
}